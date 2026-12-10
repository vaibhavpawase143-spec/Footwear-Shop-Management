package com.footwear.saas.modules.reports.cache;

import lombok.Builder;
import lombok.Data;

import java.util.Map;

@Data
@Builder
public class AnalyticsCacheMetricsSnapshot {

    private boolean cacheEnabled;
    private long generationRegistryEntries;
    private long loadSuccessCount;
    private long loadFailureCount;
    private long totalLoadDurationMs;
    private long cacheInfrastructureErrorCount;
    private long dbFallbackCount;
    private long invalidationEventCount;
    private long invalidationFailureCount;
    private Map<String, TierStats> tiers;

    @Data
    @Builder
    public static class TierStats {
        private long hitCount;
        private long missCount;
        private double hitRate;
        private long evictionCount;
        private long estimatedSize;
    }
}
