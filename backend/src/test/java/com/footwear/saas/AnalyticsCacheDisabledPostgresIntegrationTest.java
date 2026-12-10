package com.footwear.saas;

import com.footwear.saas.modules.reports.cache.AnalyticsCacheService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = "app.cache.analytics.enabled=false")
public class AnalyticsCacheDisabledPostgresIntegrationTest {

    @Autowired
    private AnalyticsCacheService analyticsCacheService;

    @Test
    @DisplayName("Rollback Switch: Application starts cleanly with app.cache.analytics.enabled=false and no Caffeine caches initialized")
    void testApplicationStartsWithCacheDisabled() {
        assertThat(analyticsCacheService.getMetricsSnapshot().isCacheEnabled()).isFalse();
        assertThat(analyticsCacheService.getTierCache(AnalyticsCacheService.TIER_REALTIME)).isNull();
        String val = analyticsCacheService.getOrLoad(AnalyticsCacheService.TIER_REALTIME, "k", () -> "direct-db");
        assertThat(val).isEqualTo("direct-db");
    }
}
