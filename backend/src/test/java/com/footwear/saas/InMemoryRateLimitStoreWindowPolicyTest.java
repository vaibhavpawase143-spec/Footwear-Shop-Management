package com.footwear.saas;

import com.footwear.saas.common.ratelimit.InMemoryRateLimitStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

public class InMemoryRateLimitStoreWindowPolicyTest {

    private InMemoryRateLimitStoreConcurrencyTest.MutableClock clock;
    private InMemoryRateLimitStore store;

    @BeforeEach
    void setUp() {
        clock = new InMemoryRateLimitStoreConcurrencyTest.MutableClock(Instant.ofEpochSecond(1_000_000L));
        store = new InMemoryRateLimitStore(50, clock);
    }

    @Test
    @DisplayName("1. Same client, same window duration: Normal sliding window quota")
    void testSameClientSameWindow() {
        String client = "client-same-win";
        for (int i = 0; i < 5; i++) {
            assertThat(store.tryAcquire(client, 5, 60)).isTrue();
        }
        assertThat(store.tryAcquire(client, 5, 60)).isFalse();

        // Advance clock past 60s
        clock.advanceSeconds(61);
        assertThat(store.tryAcquire(client, 5, 60)).isTrue();
    }

    @Test
    @DisplayName("2. Immutable Window Policy: Window duration is immutable per client record to prevent quota gaming")
    void testImmutableWindowPolicyPreservesActiveHistory() {
        String client = "client-immutable-win";
        // Client makes 3 requests under 60s window
        for (int i = 0; i < 3; i++) {
            assertThat(store.tryAcquire(client, 5, 60)).isTrue();
        }

        // Advance 30 seconds
        clock.advanceSeconds(30);

        // Client now calls with different window (120s) and maxRequests 5
        // Under immutable per-client window configuration, original 60s window is preserved
        // The 3 requests are still active within the 60s window
        assertThat(store.tryAcquire(client, 5, 120)).isTrue(); // 4th request
        assertThat(store.tryAcquire(client, 5, 120)).isTrue(); // 5th request
        assertThat(store.tryAcquire(client, 5, 120)).isFalse(); // 6th rejected

        // Retry-After reflects the client's immutable active window (60s) from t=1,000,000
        // Expires at 1,000,000 + 60 = 1,000,060. Current time: 1,000,030. Remaining: 30s
        long retryAfter = store.getRetryAfterSeconds(client, 120);
        assertThat(retryAfter).isEqualTo(30);
    }

    @Test
    @DisplayName("3. Mandatory Audit Sequence: 60s -> 10s -> 60s cannot game quota by discarding active history")
    void testAuditSequence_60s_to_10s_to_60s_CannotGameQuota() {
        String client = "client-audit-sequence";
        // 1. Same client starts with 60-second window, limit 5
        // 2. Several timestamps added (5 requests at t=1,000,000)
        for (int i = 0; i < 5; i++) {
            assertThat(store.tryAcquire(client, 5, 60)).isTrue();
        }
        // Quota saturated
        assertThat(store.tryAcquire(client, 5, 60)).isFalse();

        // Advance 20 seconds to t=1,000,020
        clock.advanceSeconds(20);

        // 3. Window transitions to 10 seconds
        // Under immutable per-client window policy, transient 10s request does NOT discard the 5 requests
        // from t=1,000,000. Active history is strictly preserved.
        assertThat(store.tryAcquire(client, 5, 10)).isFalse();

        // 4. Advance 10 more seconds to t=1,000,030
        clock.advanceSeconds(10);

        // 5. Window transitions back to 60 seconds
        // 6. Previously added timestamps are NOT lost; quota remains fully enforced!
        assertThat(store.tryAcquire(client, 5, 60)).isFalse();

        // Retry-After correctly shows remaining duration until oldest timestamp expires (60 - 30 = 30s)
        long retryAfter = store.getRetryAfterSeconds(client, 60);
        assertThat(retryAfter).isEqualTo(30);

        // Advance past 60s total (to t=1,000,061) - now all 5 timestamps age out
        clock.advanceSeconds(31);
        assertThat(store.tryAcquire(client, 5, 60)).isTrue();
    }

    @Test
    @DisplayName("4. Different clients with different window durations: Correct independent isolation")
    void testDifferentClientsDifferentWindows() {
        String shortClient = "short-client";
        String longClient = "long-client";

        // Short client uses 30s window, Long client uses 300s window
        assertThat(store.tryAcquire(shortClient, 1, 30)).isTrue();
        assertThat(store.tryAcquire(longClient, 1, 300)).isTrue();

        // Advance 35 seconds
        clock.advanceSeconds(35);

        // Short client is now eligible again
        assertThat(store.tryAcquire(shortClient, 1, 30)).isTrue();
        // Long client is still within active 300s window
        assertThat(store.tryAcquire(longClient, 1, 300)).isFalse();
    }

    @Test
    @DisplayName("5. Capacity cleanup with mixed per-client durations: Eviction respects individual record windows")
    void testCapacityCleanupWithMixedWindows() {
        int cap = 4;
        InMemoryRateLimitStore miniStore = new InMemoryRateLimitStore(cap, clock);

        // Fill capacity with different window durations at t=1,000,000:
        // Key 0: 20s window (expires t=1,000,020)
        // Key 1: 40s window (expires t=1,000,040)
        // Key 2: 60s window (expires t=1,000,060)
        // Key 3: 80s window (expires t=1,000,080)
        miniStore.tryAcquire("key-20", 1, 20);
        miniStore.tryAcquire("key-40", 1, 40);
        miniStore.tryAcquire("key-60", 1, 60);
        miniStore.tryAcquire("key-80", 1, 80);
        assertThat(miniStore.getTrackedKeyCount()).isEqualTo(4);

        // At t=1,000,010: no keys expired. Untracked rejected.
        clock.advanceSeconds(10);
        assertThat(miniStore.tryAcquire("untracked-1", 1, 60)).isFalse();

        // Advance to t=1,000,025: key-20 is expired, but key-40, key-60, key-80 are active
        clock.advanceSeconds(15);
        // Untracked request arrives: key-20 evicted, untracked-2 admitted
        boolean admitted = miniStore.tryAcquire("untracked-2", 1, 60);
        assertThat(admitted).isTrue();
        assertThat(miniStore.getTrackedKeyCount()).isEqualTo(4);

        // Verify key-40 is STILL tracked and active
        assertThat(miniStore.tryAcquire("key-40", 1, 40)).isFalse();
    }

    @Test
    @DisplayName("6. Correct Retry-After calculation under mixed policies")
    void testRetryAfterCalculationUnderMixedPolicies() {
        String clientShort = "retry-short";
        String clientLong = "retry-long";

        store.tryAcquire(clientShort, 1, 30);
        store.tryAcquire(clientLong, 1, 120);

        // Exceeded requests
        assertThat(store.tryAcquire(clientShort, 1, 30)).isFalse();
        assertThat(store.tryAcquire(clientLong, 1, 120)).isFalse();

        // Advance 10s
        clock.advanceSeconds(10);

        // Short client: remaining = 30 - 10 = 20s
        assertThat(store.getRetryAfterSeconds(clientShort, 30)).isEqualTo(20);
        // Long client: remaining = 120 - 10 = 110s
        assertThat(store.getRetryAfterSeconds(clientLong, 120)).isEqualTo(110);
    }

    @Test
    @DisplayName("7. Concurrent requests during window transition: Thread safety & invariant preservation")
    void testConcurrentRequestsDuringWindowTransition() throws Exception {
        String client = "transition-concurrent-client";
        int threads = 10;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch latch = new CountDownLatch(threads);
        AtomicInteger successCount = new AtomicInteger(0);

        // 5 threads send requests with 30s window, 5 threads with 60s window
        for (int i = 0; i < threads; i++) {
            final int id = i;
            executor.submit(() -> {
                try {
                    long window = (id % 2 == 0) ? 30L : 60L;
                    boolean ok = store.tryAcquire(client, 5, window);
                    if (ok) successCount.incrementAndGet();
                } finally {
                    latch.countDown();
                }
            });
        }

        latch.await(10, TimeUnit.SECONDS);
        executor.shutdown();

        // Exactly 5 requests allowed
        assertThat(successCount.get()).isEqualTo(5);
        assertThat(store.getTrackedKeyCount()).isEqualTo(1);
    }
}
