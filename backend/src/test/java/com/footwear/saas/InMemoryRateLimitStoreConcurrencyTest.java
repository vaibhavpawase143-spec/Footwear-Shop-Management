package com.footwear.saas;

import com.footwear.saas.common.ratelimit.InMemoryRateLimitStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

public class InMemoryRateLimitStoreConcurrencyTest {

    private MutableClock clock;

    static class MutableClock extends Clock {
        private Instant instant;

        MutableClock(Instant initial) {
            this.instant = initial;
        }

        public void advanceSeconds(long seconds) {
            this.instant = this.instant.plusSeconds(seconds);
        }

        @Override
        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }

    @BeforeEach
    void setUp() {
        clock = new MutableClock(Instant.ofEpochSecond(1_000_000L));
    }

    @Test
    @DisplayName("Test A: K-1 Admission Race — Exactly 1 of 20 concurrent threads is admitted into the final slot")
    void testKMinusOneAdmissionRace() throws Exception {
        int capacity = 50;
        InMemoryRateLimitStore store = new InMemoryRateLimitStore(capacity, clock);

        // Pre-fill exactly 49 active keys
        for (int i = 0; i < 49; i++) {
            boolean admitted = store.tryAcquire("active-client-" + i, 10, 60);
            assertThat(admitted).isTrue();
        }
        assertThat(store.getTrackedKeyCount()).isEqualTo(49);

        // Prepare 20 worker threads attempting 20 unique new keys concurrently at a barrier
        int threadCount = 20;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CyclicBarrier barrier = new CyclicBarrier(threadCount);
        CountDownLatch latch = new CountDownLatch(threadCount);
        AtomicInteger admittedCount = new AtomicInteger(0);
        AtomicInteger rejectedCount = new AtomicInteger(0);

        for (int i = 0; i < threadCount; i++) {
            final int id = i;
            executor.submit(() -> {
                try {
                    barrier.await();
                    boolean allowed = store.tryAcquire("racing-candidate-" + id, 10, 60);
                    if (allowed) {
                        admittedCount.incrementAndGet();
                    } else {
                        rejectedCount.incrementAndGet();
                    }
                } catch (Exception e) {
                    Thread.currentThread().interrupt();
                } finally {
                    latch.countDown();
                }
            });
        }

        boolean finished = latch.await(10, TimeUnit.SECONDS);
        executor.shutdown();
        assertThat(finished).isTrue();

        // INVARIANTS:
        // Exactly 1 new client must have been admitted into slot 50.
        // Exactly 19 must have been rejected.
        // Final store size must be exactly 50 and NEVER exceed 50.
        assertThat(admittedCount.get()).isEqualTo(1);
        assertThat(rejectedCount.get()).isEqualTo(19);
        assertThat(store.getTrackedKeyCount()).isEqualTo(50);
        assertThat(store.getMaxTrackedKeys()).isEqualTo(50);
    }

    @Test
    @DisplayName("Test B: Full-Capacity Pressure — Concurrent untracked rejection while existing clients retain quota")
    void testFullCapacityPressure() throws Exception {
        int capacity = 50;
        InMemoryRateLimitStore store = new InMemoryRateLimitStore(capacity, clock);

        for (int i = 0; i < capacity; i++) {
            assertThat(store.tryAcquire("key-" + i, 100, 60)).isTrue();
        }
        assertThat(store.getTrackedKeyCount()).isEqualTo(50);

        int totalThreads = 30;
        ExecutorService executor = Executors.newFixedThreadPool(totalThreads);
        CountDownLatch latch = new CountDownLatch(totalThreads);
        AtomicInteger untrackedAdmitted = new AtomicInteger(0);
        AtomicInteger untrackedRejected = new AtomicInteger(0);
        AtomicInteger existingAdmitted = new AtomicInteger(0);

        // 15 threads attempt new untracked keys
        for (int i = 0; i < 15; i++) {
            final int id = i;
            executor.submit(() -> {
                try {
                    boolean allowed = store.tryAcquire("overflow-ip-" + id, 5, 60);
                    if (allowed) untrackedAdmitted.incrementAndGet();
                    else untrackedRejected.incrementAndGet();
                } finally {
                    latch.countDown();
                }
            });
        }

        // 15 threads attempt existing tracked keys (e.g. key-0 through key-14)
        for (int i = 0; i < 15; i++) {
            final int id = i;
            executor.submit(() -> {
                try {
                    boolean allowed = store.tryAcquire("key-" + id, 100, 60);
                    if (allowed) existingAdmitted.incrementAndGet();
                } finally {
                    latch.countDown();
                }
            });
        }

        latch.await(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(untrackedAdmitted.get()).isEqualTo(0);
        assertThat(untrackedRejected.get()).isEqualTo(15);
        assertThat(existingAdmitted.get()).isEqualTo(15);
        assertThat(store.getTrackedKeyCount()).isEqualTo(50);
    }

    @Test
    @DisplayName("Test C: Single Expired Slot Race — Exactly 1 of 20 concurrent threads reuses a single expired slot")
    void testSingleExpiredSlotRace() throws Exception {
        int capacity = 50;
        InMemoryRateLimitStore store = new InMemoryRateLimitStore(capacity, clock);

        // Fill 50 keys at t=1,000,000.
        // Key 0 expires at t=1,000,030 (window 30s)
        // Keys 1..49 expire at t=1,000,060 (window 60s)
        store.tryAcquire("key-short-lived", 10, 30);
        for (int i = 1; i < capacity; i++) {
            store.tryAcquire("key-long-" + i, 10, 60);
        }
        assertThat(store.getTrackedKeyCount()).isEqualTo(50);

        // Advance clock by 35 seconds: key-short-lived is now fully expired, others are still active
        clock.advanceSeconds(35);

        int threadCount = 20;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CyclicBarrier barrier = new CyclicBarrier(threadCount);
        CountDownLatch latch = new CountDownLatch(threadCount);
        AtomicInteger admitted = new AtomicInteger(0);
        AtomicInteger rejected = new AtomicInteger(0);

        for (int i = 0; i < threadCount; i++) {
            final int id = i;
            executor.submit(() -> {
                try {
                    barrier.await();
                    boolean ok = store.tryAcquire("replacement-candidate-" + id, 10, 60);
                    if (ok) admitted.incrementAndGet();
                    else rejected.incrementAndGet();
                } catch (Exception e) {
                    Thread.currentThread().interrupt();
                } finally {
                    latch.countDown();
                }
            });
        }

        latch.await(10, TimeUnit.SECONDS);
        executor.shutdown();

        // Exactly 1 new client was admitted into the single freed slot
        assertThat(admitted.get()).isEqualTo(1);
        assertThat(rejected.get()).isEqualTo(19);
        assertThat(store.getTrackedKeyCount()).isEqualTo(50);
    }

    @Test
    @DisplayName("Test D: Concurrent Same-Client Quota — 100 concurrent requests on limit 60 yields exactly 60 admitted")
    void testConcurrentSameClientQuota() throws Exception {
        InMemoryRateLimitStore store = new InMemoryRateLimitStore(100, clock);
        String clientKey = "same-client-heavy";
        int limit = 60;
        int totalRequests = 100;

        ExecutorService executor = Executors.newFixedThreadPool(totalRequests);
        CyclicBarrier barrier = new CyclicBarrier(totalRequests);
        CountDownLatch latch = new CountDownLatch(totalRequests);
        AtomicInteger admitted = new AtomicInteger(0);
        AtomicInteger rejected = new AtomicInteger(0);

        for (int i = 0; i < totalRequests; i++) {
            executor.submit(() -> {
                try {
                    barrier.await();
                    boolean ok = store.tryAcquire(clientKey, limit, 60);
                    if (ok) admitted.incrementAndGet();
                    else rejected.incrementAndGet();
                } catch (Exception e) {
                    Thread.currentThread().interrupt();
                } finally {
                    latch.countDown();
                }
            });
        }

        latch.await(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(admitted.get()).isEqualTo(limit);
        assertThat(rejected.get()).isEqualTo(totalRequests - limit);
        assertThat(store.getTrackedKeyCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("Test E: Expiry Extension Race — Client receiving new requests during cleanup is never evicted")
    void testExpiryExtensionRace() throws Exception {
        int capacity = 5;
        InMemoryRateLimitStore store = new InMemoryRateLimitStore(capacity, clock);

        // Populate client at t=1,000,000 with 60s window (scheduled expiry t=1,000,060)
        store.tryAcquire("extending-client", 10, 60);
        for (int i = 1; i < capacity; i++) {
            store.tryAcquire("other-client-" + i, 10, 60);
        }

        // Advance clock to t=1,000,050 (10s before expiry)
        clock.advanceSeconds(50);

        // Extending-client sends a second request at t=1,000,050, extending its expiry to t=1,000,110
        boolean secondReq = store.tryAcquire("extending-client", 10, 60);
        assertThat(secondReq).isTrue();

        // Advance clock to t=1,000,070 (past the first timestamp 1,000,000, but before second 1,000,050)
        clock.advanceSeconds(20);

        // A new client arrives at capacity, triggering eviction of other-clients (expired at 1,000,060)
        boolean newCandidate = store.tryAcquire("new-candidate-after-70", 10, 60);

        // extending-client must still be present because its second timestamp is still active
        // Other clients (1..4) expired at 1,000,060 and are evicted, so capacity is freed and newCandidate admitted
        assertThat(newCandidate).isTrue();

        // extending-client is still tracked and retains active quota
        boolean extendingStillActive = store.tryAcquire("extending-client", 10, 60);
        assertThat(extendingStillActive).isTrue();
        assertThat(store.getTrackedKeyCount()).isLessThanOrEqualTo(capacity);
    }

    @Test
    @DisplayName("Test F: Retry-After Correctness — Per-client quota vs capacity exhaustion")
    void testRetryAfterCorrectness() {
        InMemoryRateLimitStore store = new InMemoryRateLimitStore(2, clock);

        // 1. Per-client quota rejection Retry-After
        String clientA = "client-a";
        store.tryAcquire(clientA, 1, 60); // 1 request allowed per 60s
        boolean quotaExceeded = store.tryAcquire(clientA, 1, 60);
        assertThat(quotaExceeded).isFalse();
        long clientARetryAfter = store.getRetryAfterSeconds(clientA, 60);
        assertThat(clientARetryAfter).isEqualTo(60);

        // Advance 20 seconds
        clock.advanceSeconds(20);
        clientARetryAfter = store.getRetryAfterSeconds(clientA, 60);
        assertThat(clientARetryAfter).isEqualTo(40);

        // 2. Capacity exhaustion Retry-After for untracked client
        String clientB = "client-b";
        store.tryAcquire(clientB, 10, 60); // fills 2nd slot. Both slots active.
        assertThat(store.getTrackedKeyCount()).isEqualTo(2);

        String untrackedClient = "untracked-c";
        boolean capacityRejected = store.tryAcquire(untrackedClient, 10, 60);
        assertThat(capacityRejected).isFalse();

        // At capacity, retry-after tells untracked client when the earliest slot frees up
        long capacityRetryAfter = store.getRetryAfterSeconds(untrackedClient, 60);
        assertThat(capacityRetryAfter).isGreaterThanOrEqualTo(1);
        assertThat(capacityRetryAfter).isLessThanOrEqualTo(60);
    }

    @Test
    @DisplayName("Test G: Internal Structure Capacity — Map remains strictly bounded, no secondary leaks")
    void testInternalStructureCapacity() {
        int capacity = 100;
        InMemoryRateLimitStore store = new InMemoryRateLimitStore(capacity, clock);

        for (int i = 0; i < 500; i++) {
            store.tryAcquire("test-key-" + i, 5, 60);
            assertThat(store.getTrackedKeyCount()).isLessThanOrEqualTo(capacity);
        }

        assertThat(store.getTrackedKeyCount()).isEqualTo(capacity);

        // Clear resets all structures cleanly
        store.clear();
        assertThat(store.getTrackedKeyCount()).isEqualTo(0);
    }

    @Test
    @DisplayName("Test H: Regression and Reset — Full reset and normal sliding window operation")
    void testRegressionAndReset() {
        InMemoryRateLimitStore store = new InMemoryRateLimitStore(10, clock);

        for (int i = 0; i < 10; i++) {
            store.tryAcquire("ip-" + i, 5, 60);
        }
        assertThat(store.getTrackedKeyCount()).isEqualTo(10);

        // Reset individual key
        store.reset("ip-3");
        assertThat(store.getTrackedKeyCount()).isEqualTo(9);

        // Now a new key can be admitted
        boolean admitted = store.tryAcquire("new-ip-after-reset", 5, 60);
        assertThat(admitted).isTrue();
        assertThat(store.getTrackedKeyCount()).isEqualTo(10);

        // Clear all
        store.clear();
        assertThat(store.getTrackedKeyCount()).isEqualTo(0);

        // 60 requests per minute behavior for standard client
        String normalClient = "standard-client";
        for (int i = 0; i < 60; i++) {
            assertThat(store.tryAcquire(normalClient, 60, 60)).isTrue();
        }
        // 61st request in the same window rejected
        assertThat(store.tryAcquire(normalClient, 60, 60)).isFalse();

        // After 60 seconds, new requests permitted
        clock.advanceSeconds(60);
        assertThat(store.tryAcquire(normalClient, 60, 60)).isTrue();
    }

    @Test
    @DisplayName("Test I: Deterministic Concurrency — testLookupVsExpiryEvictionRace with exactly one expired client")
    void testLookupVsExpiryEvictionRace() throws Exception {
        int capacity = 5;
        InMemoryRateLimitStore store = new InMemoryRateLimitStore(capacity, clock);
        int totalRounds = 50;

        for (int round = 0; round < totalRounds; round++) {
            store.clear();

            // 1. Register client-0 at t=1,000,000 with a 60s window
            assertThat(store.tryAcquire("client-0", 5, 60)).isTrue();

            // 2. Advance clock by 30 seconds to t=1,000,030
            clock.advanceSeconds(30);

            // 3. Register client-1 through client-4 at t=1,000,030 with 60s window
            // Now all 5 capacity slots are occupied
            for (int i = 1; i < capacity; i++) {
                assertThat(store.tryAcquire("client-" + i, 5, 60)).isTrue();
            }
            assertThat(store.getTrackedKeyCount()).isEqualTo(capacity);

            // 4. Advance clock by 30 seconds to t=1,000,060
            // At this precise moment:
            // - client-0 is 60 seconds old -> its request is fully EXPIRED (eligible for eviction)
            // - client-1 through client-4 are 30 seconds old -> their requests are ACTIVE (remaining window = 30s)
            // INVARIANT: EXACTLY ONE client (client-0) has an expired history; remaining 4 clients are active!
            clock.advanceSeconds(30);

            // 5. Concurrent race:
            // Thread 1: attempts to access/extend client-0 (tryAcquire("client-0", 5, 60))
            // Thread 2: attempts to admit new untracked key "untracked-race", which triggers eviction sweep at capacity
            ExecutorService executor = Executors.newFixedThreadPool(2);
            CyclicBarrier barrier = new CyclicBarrier(2);
            CountDownLatch latch = new CountDownLatch(2);

            AtomicBoolean thread1Success = new AtomicBoolean(false);
            AtomicBoolean thread2Success = new AtomicBoolean(false);

            executor.submit(() -> {
                try {
                    barrier.await();
                    thread1Success.set(store.tryAcquire("client-0", 5, 60));
                } catch (Exception e) {
                    Thread.currentThread().interrupt();
                } finally {
                    latch.countDown();
                }
            });

            executor.submit(() -> {
                try {
                    barrier.await();
                    thread2Success.set(store.tryAcquire("untracked-race", 5, 60));
                } catch (Exception e) {
                    Thread.currentThread().interrupt();
                } finally {
                    latch.countDown();
                }
            });

            assertThat(latch.await(5, TimeUnit.SECONDS)).isTrue();
            executor.shutdown();

            // 6. Verification of Invariants under store monitor serialization:
            // a. Exactly one thread must succeed because capacity is strictly 5:
            //    - If Thread 1 wins: client-0 is refreshed/active -> no keys are expired -> Thread 2 is capacity-rejected
            //    - If Thread 2 wins: client-0 is evicted -> untracked-race takes the 1 freed slot -> Thread 1 sees full capacity and is rejected
            boolean t1 = thread1Success.get();
            boolean t2 = thread2Success.get();
            assertThat(t1 ^ t2)
                    .as("Under strict store monitor serialization, exactly one of the racing threads must succeed (T1=" + t1 + ", T2=" + t2 + ")")
                    .isTrue();

            // b. Final store size must NEVER exceed capacity
            assertThat(store.getTrackedKeyCount())
                    .as("Store size must strictly remain at capacity bound")
                    .isEqualTo(capacity);

            // c. Existing 4 active clients (client-1 through client-4) MUST retain their active histories
            for (int i = 1; i < capacity; i++) {
                long retryAfter = store.getRetryAfterSeconds("client-" + i, 60);
                assertThat(retryAfter)
                        .as("Active client-" + i + " history must be preserved; retryAfter should reflect remaining window")
                        .isGreaterThan(0L)
                        .isLessThanOrEqualTo(30L);
            }

            // d. Detached object verification:
            // If Thread 1 succeeded, client-0 must be tracked in the store and its quota strictly enforced
            if (t1) {
                assertThat(store.getRetryAfterSeconds("client-0", 60)).isGreaterThan(0L);
                // 4 more requests must be allowed (total 5)
                for (int r = 0; r < 4; r++) {
                    assertThat(store.tryAcquire("client-0", 5, 60))
                            .as("Client-0 request " + (r + 2) + " must succeed under quota of 5")
                            .isTrue();
                }
                // 6th request must be rejected
                assertThat(store.tryAcquire("client-0", 5, 60))
                        .as("Client-0 quota of 5 must be strictly enforced (no unrecorded detached requests)")
                        .isFalse();
            } else {
                // If Thread 2 succeeded, untracked-race must be tracked in the store
                assertThat(store.getRetryAfterSeconds("untracked-race", 60)).isGreaterThan(0L);
            }
        }
    }
}
