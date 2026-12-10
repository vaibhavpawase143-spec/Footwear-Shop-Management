package com.footwear.saas.common.ratelimit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Thread-safe, strictly hard-bounded in-memory sliding window implementation of {@link RateLimitStore}.
 *
 * <p><strong>HARD CAPACITY INVARIANT:</strong>
 * {@code store.size() <= maxTrackedKeys} is guaranteed under all conditions, including heavy concurrent
 * requests and distributed unique IP floods, via atomic synchronization discipline.
 *
 * <p><strong>ACTIVE CLIENT QUOTA INTEGRITY:</strong>
 * Active client sliding-window histories are NEVER evicted, reset, or overwritten to admit new IPs.
 * Only keys whose entire request history has aged out of their active window are eligible for eviction.
 * When the store reaches capacity and all keys are active, new untracked IPs are safely rejected
 * (Strategy A - Capacity Rejection with HTTP 429 and {@code Retry-After}), protecting JVM heap memory
 * from unbounded expansion.
 *
 * <p><strong>PERFORMANCE OPTIMIZATION:</strong>
 * Maintains {@code nextEarliestExpirySec} to ensure that when the store is full of active keys,
 * repeated unique IP rejections execute in O(1) time without triggering repeated O(K) map sweeps.
 */
@Component
public class InMemoryRateLimitStore implements RateLimitStore {

    private static final Logger log = LoggerFactory.getLogger(InMemoryRateLimitStore.class);
    public static final int DEFAULT_MAX_TRACKED_KEYS = 10000;

    private final int maxTrackedKeys;
    private final Map<String, ClientRecord> store = new HashMap<>();
    private Clock clock;
    private long nextEarliestExpirySec = 0L;

    private static final class ClientRecord {
        final Deque<Long> timestamps;
        final long windowSeconds;
        volatile boolean valid = true;

        ClientRecord(long initialTimestamp, long windowSeconds) {
            this.timestamps = new ArrayDeque<>();
            this.timestamps.addLast(initialTimestamp);
            this.windowSeconds = windowSeconds;
        }
    }

    public InMemoryRateLimitStore() {
        this(DEFAULT_MAX_TRACKED_KEYS, Clock.systemUTC());
    }

    @Autowired
    public InMemoryRateLimitStore(
            @Value("${app.security.public-invoice-rate-limit.max-tracked-keys:10000}") int maxTrackedKeys
    ) {
        this(maxTrackedKeys, Clock.systemUTC());
    }

    public InMemoryRateLimitStore(int maxTrackedKeys, Clock clock) {
        this.maxTrackedKeys = Math.max(1, maxTrackedKeys);
        this.clock = clock != null ? clock : Clock.systemUTC();
    }

    public synchronized void setClock(Clock clock) {
        this.clock = clock != null ? clock : Clock.systemUTC();
    }

    public int getMaxTrackedKeys() {
        return maxTrackedKeys;
    }

    @Override
    public synchronized int getTrackedKeyCount() {
        return store.size();
    }

    @Override
    public synchronized boolean tryAcquire(String key, int maxRequests, long windowSeconds) {
        long now = clock.instant().getEpochSecond();

        ClientRecord record = store.get(key);

        if (record != null && record.valid) {
            // Already tracked key: prune expired timestamps within active window.
            // Invariant: client's window configuration is immutable for the lifetime of the record
            // to strictly preserve active history and prevent quota gaming via transient shorter windows.
            long effectiveWindow = record.windowSeconds;
            long windowStart = now - effectiveWindow;
            while (!record.timestamps.isEmpty() && record.timestamps.peekFirst() <= windowStart) {
                record.timestamps.pollFirst();
            }

            if (record.timestamps.size() >= maxRequests) {
                return false;
            }

            record.timestamps.addLast(now);
            updateNextExpiryOnInsert(now, effectiveWindow);
            return true;
        }

        // New untracked IP: check if store is at maximum capacity
        if (store.size() >= maxTrackedKeys) {
            // If now has reached or passed next earliest expiry, attempt eviction sweep
            if (now >= nextEarliestExpirySec) {
                evictExpired(now);
            }

            // If still at capacity, enforce strict hard limit (Strategy A: Capacity Rejection)
            if (store.size() >= maxTrackedKeys) {
                log.warn("Rate limit store capacity reached ({}/{}). Rejecting untracked key {}",
                        store.size(), maxTrackedKeys, key);
                return false;
            }
        }

        // Capacity available: admit new key safely
        store.put(key, new ClientRecord(now, windowSeconds));
        updateNextExpiryOnInsert(now, windowSeconds);
        return true;
    }

    @Override
    public synchronized long getRetryAfterSeconds(String key, long windowSeconds) {
        long now = clock.instant().getEpochSecond();

        ClientRecord record = store.get(key);
        if (record == null || !record.valid) {
            // If key is untracked and store is full, retry-after is until next capacity slot frees up
            if (store.size() >= maxTrackedKeys && nextEarliestExpirySec > now) {
                return Math.max(1, nextEarliestExpirySec - now);
            }
            return 1L;
        }

        long effectiveWindow = record.windowSeconds;
        long windowStart = now - effectiveWindow;

        // Prune expired
        while (!record.timestamps.isEmpty() && record.timestamps.peekFirst() <= windowStart) {
            record.timestamps.pollFirst();
        }

        if (record.timestamps.isEmpty()) {
            return 0L;
        }

        Long oldest = record.timestamps.peekFirst();
        if (oldest == null || oldest <= windowStart) {
            return 0L;
        }

        return Math.max(1, (oldest + effectiveWindow) - now);
    }

    @Override
    public synchronized void reset(String key) {
        ClientRecord record = store.remove(key);
        if (record != null) {
            record.valid = false;
        }
        if (store.isEmpty()) {
            nextEarliestExpirySec = 0L;
        }
    }

    @Override
    public synchronized void clear() {
        for (ClientRecord record : store.values()) {
            record.valid = false;
        }
        store.clear();
        nextEarliestExpirySec = 0L;
    }

    private void updateNextExpiryOnInsert(long insertTime, long windowSeconds) {
        long keyExpiry = insertTime + windowSeconds;
        if (nextEarliestExpirySec == 0L || keyExpiry < nextEarliestExpirySec) {
            nextEarliestExpirySec = keyExpiry;
        }
    }

    private void evictExpired(long now) {
        long minActiveExpiry = Long.MAX_VALUE;
        Iterator<Map.Entry<String, ClientRecord>> iterator = store.entrySet().iterator();

        while (iterator.hasNext()) {
            Map.Entry<String, ClientRecord> entry = iterator.next();
            ClientRecord record = entry.getValue();
            long keyWindowStart = now - record.windowSeconds;

            while (!record.timestamps.isEmpty() && record.timestamps.peekFirst() <= keyWindowStart) {
                record.timestamps.pollFirst();
            }

            if (record.timestamps.isEmpty()) {
                record.valid = false;
                iterator.remove();
            } else {
                Long newest = record.timestamps.peekLast();
                if (newest != null) {
                    long keyExpiry = newest + record.windowSeconds;
                    if (keyExpiry < minActiveExpiry) {
                        minActiveExpiry = keyExpiry;
                    }
                }
            }
        }

        nextEarliestExpirySec = (minActiveExpiry == Long.MAX_VALUE) ? 0L : minActiveExpiry;
    }
}
