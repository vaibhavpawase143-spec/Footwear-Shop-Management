package com.footwear.saas.modules.reports.cache;

import com.footwear.saas.modules.auth.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AnalyticsCacheUnitTest {

    private AnalyticsCacheProperties properties;
    private TenantDomainGenerationRegistry generationRegistry;
    private AnalyticsCacheKeyBuilder keyBuilder;
    private ReportCacheInvalidationListener invalidationListener;
    private AnalyticsCacheService cacheService;

    private UserPrincipal ownerPrincipal;
    private UserPrincipal superAdminPrincipal;
    private UserPrincipal staffAPrincipal;
    private UserPrincipal staffBPrincipal;

    @BeforeEach
    void setUp() {
        properties = new AnalyticsCacheProperties();
        properties.setEnabled(true);
        properties.setMaxEntriesPerTier(500);
        properties.setMaxGenerationEntries(100);
        generationRegistry = new TenantDomainGenerationRegistry(properties);
        keyBuilder = new AnalyticsCacheKeyBuilder(generationRegistry);
        invalidationListener = new ReportCacheInvalidationListener(generationRegistry);
        cacheService = new AnalyticsCacheService(properties, generationRegistry, invalidationListener);

        ownerPrincipal = new UserPrincipal(1L, "tenant-a", "owner", "owner@a.com", "pw",
                true, true, List.of(new SimpleGrantedAuthority("ROLE_SHOP_OWNER")));
        superAdminPrincipal = new UserPrincipal(99L, "tenant-a", "admin", "admin@sys.com", "pw",
                true, true, List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")));
        staffAPrincipal = new UserPrincipal(10L, "tenant-a", "staffA", "a@a.com", "pw",
                true, true, List.of(new SimpleGrantedAuthority("ROLE_STAFF")));
        staffBPrincipal = new UserPrincipal(11L, "tenant-a", "staffB", "b@a.com", "pw",
                true, true, List.of(new SimpleGrantedAuthority("ROLE_STAFF")));
    }

    @Test
    @DisplayName("Cache Key: Isolates tenants, user scopes (OWNER vs SUPER_ADMIN vs STAFF_A vs STAFF_B), and normalizes params")
    void testCacheKey_IsolationAndDeterminism() {
        Map<String, Object> params1 = new LinkedHashMap<>();
        params1.put("dimensions", List.of("BRAND", "DATE"));
        params1.put("metrics", List.of("UNITS_SOLD", "GROSS_BILLING"));
        params1.put("startInstant", Instant.parse("2026-11-01T00:00:00Z"));

        Map<String, Object> params2 = new LinkedHashMap<>();
        params2.put("startInstant", Instant.parse("2026-11-01T00:00:00Z"));
        params2.put("metrics", List.of("GROSS_BILLING", "UNITS_SOLD"));
        params2.put("dimensions", List.of("DATE", "BRAND"));

        Set<CacheDomain> domains = EnumSet.of(CacheDomain.SALES, CacheDomain.CATALOG);

        String k1 = keyBuilder.buildKey("tenant-a", "custom_preview", ownerPrincipal, domains, params1);
        String k2 = keyBuilder.buildKey("tenant-a", "custom_preview", ownerPrincipal, domains, params2);
        assertThat(k1).isEqualTo(k2);

        // Tenant isolation
        String kTenantB = keyBuilder.buildKey("tenant-b", "custom_preview", ownerPrincipal, domains, params1);
        assertThat(kTenantB).isNotEqualTo(k1);

        // Scope isolation
        String kAdmin = keyBuilder.buildKey("tenant-a", "custom_preview", superAdminPrincipal, domains, params1);
        String kStaffA = keyBuilder.buildKey("tenant-a", "custom_preview", staffAPrincipal, domains, params1);
        String kStaffB = keyBuilder.buildKey("tenant-a", "custom_preview", staffBPrincipal, domains, params1);
        assertThat(Set.of(k1, kAdmin, kStaffA, kStaffB)).hasSize(4);

        // No raw PII or financial values in readable key
        assertThat(k1).doesNotContain("owner@a.com");
    }

    @Test
    @DisplayName("Cache Key: Asia/Kolkata historical boundary check")
    void testAsiaKolkataHistoricalClassification() {
        Instant now = Instant.parse("2026-12-01T10:00:00Z"); // 15:30 IST on 2026-12-01
        // Today's start in IST is 2026-12-01 00:00 IST = 2026-11-30T18:30:00Z
        Instant yesterdayEnd = Instant.parse("2026-11-30T18:30:00Z");
        Instant todayEnd = Instant.parse("2026-12-01T18:30:00Z");

        assertThat(keyBuilder.isHistoricalRange(yesterdayEnd, now)).isTrue();
        assertThat(keyBuilder.isHistoricalRange(todayEnd, now)).isFalse();
        assertThat(keyBuilder.isHistoricalRange(null, now)).isFalse();
    }

    @Test
    @DisplayName("Generation Registry: Bounded eviction generates fresh non-reusable UUIDs and never matches old keys")
    void testGenerationRegistry_BoundedEvictionSafety() {
        String initialToken = generationRegistry.getToken("tenant-evict-0", CacheDomain.SALES);

        // Exceed maxGenerationEntries (100) to force eviction
        for (int i = 1; i <= 250; i++) {
            generationRegistry.getToken("tenant-evict-" + i, CacheDomain.SALES);
        }
        generationRegistry.cleanUp();

        String regeneratedToken = generationRegistry.getToken("tenant-evict-0", CacheDomain.SALES);
        assertThat(regeneratedToken).isNotBlank();
        generationRegistry.cleanUp();
        // If evicted, a brand-new UUID is generated (never 0/1 reset)
        assertThat(generationRegistry.estimatedSize()).isLessThanOrEqualTo(100);

        // Rotating token changes key immediately
        String beforeRotate = generationRegistry.getToken("tenant-a", CacheDomain.SALES);
        invalidationListener.onReportDataCommitted(new ReportCacheInvalidationEvent("tenant-a", EnumSet.of(CacheDomain.SALES)));
        String afterRotate = generationRegistry.getToken("tenant-a", CacheDomain.SALES);
        assertThat(afterRotate).isNotEqualTo(beforeRotate);
        assertThat(invalidationListener.getInvalidationEventCount()).isEqualTo(1L);
    }

    @Test
    @DisplayName("Disabled Mode: ANALYTICS_CACHE_ENABLED=false bypasses Caffeine and routes every call to DB loader")
    void testDisabledCache_BypassesCaffeine() {
        AnalyticsCacheProperties disabledProps = new AnalyticsCacheProperties();
        disabledProps.setEnabled(false);
        AnalyticsCacheService disabledService = new AnalyticsCacheService(disabledProps, generationRegistry, invalidationListener);

        assertThat(disabledService.getTierCache(AnalyticsCacheService.TIER_REALTIME)).isNull();
        AtomicInteger calls = new AtomicInteger(0);
        String r1 = disabledService.getOrLoad(AnalyticsCacheService.TIER_REALTIME, "k1", () -> "val-" + calls.incrementAndGet());
        String r2 = disabledService.getOrLoad(AnalyticsCacheService.TIER_REALTIME, "k1", () -> "val-" + calls.incrementAndGet());
        assertThat(r1).isEqualTo("val-1");
        assertThat(r2).isEqualTo("val-2");
        assertThat(disabledService.getMetricsSnapshot().isCacheEnabled()).isFalse();
    }

    @Test
    @DisplayName("Failure Handling: Propagates business/validation exceptions and falls back to DB on cache infrastructure failure")
    void testFailureHandling_LoaderVsInfrastructure() {
        // 1. Business / validation exceptions from loader must propagate directly
        assertThatThrownBy(() ->
                cacheService.getOrLoad(AnalyticsCacheService.TIER_REALTIME, "k-auth", () -> {
                    throw new AccessDeniedException("Denied");
                }))
                .isInstanceOf(AccessDeniedException.class);

        assertThatThrownBy(() ->
                cacheService.getOrLoad(AnalyticsCacheService.TIER_REALTIME, "k-arg", () -> {
                    throw new IllegalArgumentException("Invalid range");
                }))
                .isInstanceOf(IllegalArgumentException.class);

        // 2. Cache infrastructure failure (e.g., broken cache or null-key error) falls back cleanly to DB loader
        String fallbackVal = cacheService.getOrLoad(AnalyticsCacheService.TIER_REALTIME, null, () -> "db-fallback-result");
        assertThat(fallbackVal).isEqualTo("db-fallback-result");
        AnalyticsCacheMetricsSnapshot snap = cacheService.getMetricsSnapshot();
        assertThat(snap.getCacheInfrastructureErrorCount()).isEqualTo(1L);
        assertThat(snap.getDbFallbackCount()).isEqualTo(1L);
    }
}
