package com.footwear.saas;

import com.footwear.saas.common.ratelimit.InMemoryRateLimitStore;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

public class InMemoryRateLimitStoreCapacityTest {

    // Helper mutable clock for deterministic sliding-window time travel
    static class MutableClock extends Clock {
        private Instant now;
        private final ZoneId zone;

        public MutableClock(Instant initial, ZoneId zone) {
            this.now = initial;
            this.zone = zone;
        }

        public void advanceSeconds(long seconds) {
            this.now = this.now.plusSeconds(seconds);
        }

        @Override
        public ZoneId getZone() {
            return zone;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return new MutableClock(now, zone);
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    @Test
    @DisplayName("Case 1 & 2: Keys admitted below capacity up to exact maximum limit")
    void testKeysAdmittedUpToCapacity() {
        int maxCapacity = 20;
        InMemoryRateLimitStore store = new InMemoryRateLimitStore(maxCapacity);

        for (int i = 1; i <= maxCapacity; i++) {
            boolean allowed = store.tryAcquire("client-ip-" + i, 60, 60);
            assertThat(allowed).isTrue();
        }

        assertThat(store.getTrackedKeyCount()).isEqualTo(maxCapacity);
    }

    @Test
    @DisplayName("Case 3 & 4: 10,001st key is rejected and tracked keys never exceed configured capacity")
    void testHardCapacityEnforcedOnOverflow() {
        int maxCapacity = 50;
        InMemoryRateLimitStore store = new InMemoryRateLimitStore(maxCapacity);

        // Fill capacity
        for (int i = 1; i <= maxCapacity; i++) {
            boolean allowed = store.tryAcquire("active-ip-" + i, 60, 60);
            assertThat(allowed).isTrue();
        }

        assertThat(store.getTrackedKeyCount()).isEqualTo(maxCapacity);

        // Attempt 25 additional unique IPs
        for (int i = maxCapacity + 1; i <= maxCapacity + 25; i++) {
            boolean allowed = store.tryAcquire("overflow-ip-" + i, 60, 60);
            assertThat(allowed).isFalse(); // Strategy A: Capacity Rejection
        }

        // Hard invariant check: count must NEVER exceed maxCapacity
        assertThat(store.getTrackedKeyCount()).isEqualTo(maxCapacity);
    }

    @Test
    @DisplayName("Case 5 & 6: Expired keys evicted and new unique IPs admitted without Thread.sleep")
    void testExpiredKeysEvictedAndNewKeysAdmitted() {
        MutableClock mutableClock = new MutableClock(Instant.ofEpochSecond(1000000L), ZoneId.of("UTC"));
        int maxCapacity = 10;
        InMemoryRateLimitStore store = new InMemoryRateLimitStore(maxCapacity, mutableClock);

        // Fill with 10 keys at t=1000000
        for (int i = 1; i <= maxCapacity; i++) {
            assertThat(store.tryAcquire("batch1-ip-" + i, 60, 60)).isTrue();
        }
        assertThat(store.getTrackedKeyCount()).isEqualTo(10);

        // 11th key at t=1000000 rejected
        assertThat(store.tryAcquire("untracked-ip", 60, 60)).isFalse();

        // Advance time by 61 seconds (past 60s sliding window)
        mutableClock.advanceSeconds(61);

        // At t=1000061, all batch1 keys are expired. Attempt to add new key
        boolean admitted = store.tryAcquire("new-ip-admitted", 60, 60);
        assertThat(admitted).isTrue();

        // Expired batch1 keys are safely pruned; new key is registered
        assertThat(store.getTrackedKeyCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("Case 7 & 8: Active client history and throttling intact during capacity pressure")
    void testActiveClientHistoryPreservedUnderCapacity() {
        MutableClock mutableClock = new MutableClock(Instant.ofEpochSecond(2000000L), ZoneId.of("UTC"));
        int maxCapacity = 5;
        InMemoryRateLimitStore store = new InMemoryRateLimitStore(maxCapacity, mutableClock);

        // Key 1 consumes 3 tokens
        String key1 = "vip-client";
        store.tryAcquire(key1, 3, 60);
        store.tryAcquire(key1, 3, 60);
        store.tryAcquire(key1, 3, 60);

        // Key 1 is now throttled (3 of 3 used)
        assertThat(store.tryAcquire(key1, 3, 60)).isFalse();

        // Fill remaining 4 slots with other keys
        for (int i = 2; i <= 5; i++) {
            store.tryAcquire("other-ip-" + i, 10, 60);
        }
        assertThat(store.getTrackedKeyCount()).isEqualTo(5);

        // New untracked IP arrives at capacity
        assertThat(store.tryAcquire("attacker-ip", 10, 60)).isFalse();

        // Verify Key 1's active quota history was NOT reset by the capacity rejection
        assertThat(store.tryAcquire(key1, 3, 60)).isFalse();
        assertThat(store.getRetryAfterSeconds(key1, 60)).isGreaterThan(0L);
    }

    @Test
    @DisplayName("Case 9 & 10: Retry-After returned for untracked key at full capacity")
    void testRetryAfterForUntrackedKeyAtCapacity() {
        MutableClock mutableClock = new MutableClock(Instant.ofEpochSecond(3000000L), ZoneId.of("UTC"));
        int maxCapacity = 5;
        InMemoryRateLimitStore store = new InMemoryRateLimitStore(maxCapacity, mutableClock);

        // Fill store at t=3000000 with 60s window
        for (int i = 1; i <= maxCapacity; i++) {
            store.tryAcquire("ip-" + i, 10, 60);
        }

        // Advance 20 seconds to t=3000020
        mutableClock.advanceSeconds(20);

        // Untracked IP queries Retry-After
        long retryAfter = store.getRetryAfterSeconds("stranger-ip", 60);

        // Slot will free up at 3000000 + 60 = 3000060. Current is 3000020.
        // Retry-After should be approximately 40 seconds
        assertThat(retryAfter).isEqualTo(40L);
    }

    @Test
    @DisplayName("Case 12: Concurrent unique-IP registration strictly enforces capacity limit")
    void testConcurrentCapacityRegistrationSafety() throws Exception {
        int maxCapacity = 50;
        int numThreads = 10;
        int requestsPerThread = 20; // 200 total unique IPs attempting registration
        InMemoryRateLimitStore store = new InMemoryRateLimitStore(maxCapacity);

        ExecutorService executor = Executors.newFixedThreadPool(numThreads);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(numThreads);
        AtomicInteger totalAdmitted = new AtomicInteger(0);

        for (int t = 0; t < numThreads; t++) {
            final int threadId = t;
            executor.submit(() -> {
                try {
                    startLatch.await();
                    for (int r = 0; r < requestsPerThread; r++) {
                        String uniqueKey = "thread-" + threadId + "-ip-" + r;
                        if (store.tryAcquire(uniqueKey, 60, 60)) {
                            totalAdmitted.incrementAndGet();
                        }
                    }
                } catch (InterruptedException ignored) {
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown(); // Simultaneous launch
        boolean finished = doneLatch.await(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(finished).isTrue();
        // Invariant: total admitted must equal exactly maxCapacity
        assertThat(totalAdmitted.get()).isEqualTo(maxCapacity);
        // Invariant: stored key count must never exceed maxCapacity
        assertThat(store.getTrackedKeyCount()).isEqualTo(maxCapacity);
    }

    @Test
    @DisplayName("Case 14: Reset and clear maintain internal state consistency")
    void testResetAndClearConsistency() {
        InMemoryRateLimitStore store = new InMemoryRateLimitStore(10);
        store.tryAcquire("ip-1", 10, 60);
        store.tryAcquire("ip-2", 10, 60);
        assertThat(store.getTrackedKeyCount()).isEqualTo(2);

        store.reset("ip-1");
        assertThat(store.getTrackedKeyCount()).isEqualTo(1);

        store.clear();
        assertThat(store.getTrackedKeyCount()).isEqualTo(0);
    }

    @Test
    @DisplayName("Full Scale: Exactly 10,000 keys tracked; 10,001st key rejected at capacity")
    void testTenThousandKeyCapacityEnforcement() {
        InMemoryRateLimitStore store = new InMemoryRateLimitStore(InMemoryRateLimitStore.DEFAULT_MAX_TRACKED_KEYS);

        // Admit 10,000 keys
        for (int i = 1; i <= 10000; i++) {
            boolean allowed = store.tryAcquire("client-" + i, 60, 60);
            assertThat(allowed).isTrue();
        }

        assertThat(store.getTrackedKeyCount()).isEqualTo(10000);

        // 10,001st key must be rejected
        boolean overflowAllowed = store.tryAcquire("client-10001", 60, 60);
        assertThat(overflowAllowed).isFalse();

        // Tracked count remains strictly 10,000
        assertThat(store.getTrackedKeyCount()).isEqualTo(10000);
    }
}
