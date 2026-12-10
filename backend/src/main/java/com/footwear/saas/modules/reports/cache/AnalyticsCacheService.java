package com.footwear.saas.modules.reports.cache;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.stats.CacheStats;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

/**
 * Single-instance L1 Caffeine cache service with bounded tiers, atomic per-key single-flight loading,
 * clean disabled-mode bypass, and safe PostgreSQL fallback on cache infrastructure errors.
 */
@Service
public class AnalyticsCacheService {

    private static final Logger log = LoggerFactory.getLogger(AnalyticsCacheService.class);

    public static final String TIER_REALTIME = "reports:realtime";
    public static final String TIER_HISTORICAL = "reports:historical";
    public static final String TIER_OPERATIONAL = "reports:operational";
    public static final String TIER_GST_CURRENT = "reports:gst:current";
    public static final String TIER_GST_HISTORICAL = "reports:gst:historical";

    private final AnalyticsCacheProperties properties;
    private final TenantDomainGenerationRegistry generationRegistry;
    private final ReportCacheInvalidationListener invalidationListener;
    private final Map<String, Cache<String, Object>> tierCaches;

    private final AtomicLong loadSuccessCount = new AtomicLong(0);
    private final AtomicLong loadFailureCount = new AtomicLong(0);
    private final AtomicLong totalLoadDurationNanos = new AtomicLong(0);
    private final AtomicLong cacheErrorCount = new AtomicLong(0);
    private final AtomicLong dbFallbackCount = new AtomicLong(0);

    public AnalyticsCacheService(
            AnalyticsCacheProperties properties,
            TenantDomainGenerationRegistry generationRegistry,
            ReportCacheInvalidationListener invalidationListener
    ) {
        this.properties = properties;
        this.generationRegistry = generationRegistry;
        this.invalidationListener = invalidationListener;
        this.tierCaches = new LinkedHashMap<>();

        if (properties.isEnabled()) {
            long maxEntries = Math.max(10, properties.getMaxEntriesPerTier());
            boolean stats = properties.isRecordStats();
            tierCaches.put(TIER_REALTIME, buildCache(Duration.ofSeconds(Math.max(1, properties.getRealtimeTtlSeconds())), maxEntries, stats));
            tierCaches.put(TIER_HISTORICAL, buildCache(Duration.ofMinutes(Math.max(1, properties.getHistoricalTtlMinutes())), maxEntries, stats));
            tierCaches.put(TIER_OPERATIONAL, buildCache(Duration.ofSeconds(Math.max(1, properties.getOperationalTtlSeconds())), maxEntries, stats));
            tierCaches.put(TIER_GST_CURRENT, buildCache(Duration.ofSeconds(Math.max(1, properties.getGstCurrentTtlSeconds())), maxEntries, stats));
            tierCaches.put(TIER_GST_HISTORICAL, buildCache(Duration.ofMinutes(Math.max(1, properties.getGstHistoricalTtlMinutes())), maxEntries, stats));
        }
    }

    private Cache<String, Object> buildCache(Duration ttl, long maxEntries, boolean recordStats) {
        Caffeine<Object, Object> builder = Caffeine.newBuilder()
                .maximumSize(maxEntries)
                .expireAfterWrite(ttl);
        if (recordStats) {
            builder.recordStats();
        }
        return builder.build();
    }

    @SuppressWarnings("unchecked")
    public <T> T getOrLoad(String tierName, String key, Supplier<T> dbLoader) {
        if (!properties.isEnabled()) {
            return dbLoader.get();
        }

        Cache<String, Object> cache = tierCaches.get(tierName);
        if (cache == null) {
            return dbLoader.get();
        }

        try {
            return (T) cache.get(key, k -> {
                long start = System.nanoTime();
                try {
                    T loaded = dbLoader.get();
                    loadSuccessCount.incrementAndGet();
                    totalLoadDurationNanos.addAndGet(System.nanoTime() - start);
                    return loaded;
                } catch (RuntimeException ex) {
                    loadFailureCount.incrementAndGet();
                    totalLoadDurationNanos.addAndGet(System.nanoTime() - start);
                    throw new LoaderExecutionException(ex);
                }
            });
        } catch (LoaderExecutionException ex) {
            // Propagate business/validation/database exceptions from the loader directly
            throw ex.getOriginal();
        } catch (RuntimeException cacheInfraEx) {
            // Distinguish cache infrastructure errors and fall back cleanly to PostgreSQL
            cacheErrorCount.incrementAndGet();
            dbFallbackCount.incrementAndGet();
            log.warn("Analytics cache infrastructure failure on tier {}; falling back to PostgreSQL", tierName, cacheInfraEx);
            return dbLoader.get();
        }
    }

    public Cache<String, Object> getTierCache(String tierName) {
        return tierCaches.get(tierName);
    }

    public AnalyticsCacheMetricsSnapshot getMetricsSnapshot() {
        Map<String, AnalyticsCacheMetricsSnapshot.TierStats> tierStatsMap = new LinkedHashMap<>();
        for (Map.Entry<String, Cache<String, Object>> entry : tierCaches.entrySet()) {
            Cache<String, Object> cache = entry.getValue();
            CacheStats stats = cache.stats();
            tierStatsMap.put(entry.getKey(), AnalyticsCacheMetricsSnapshot.TierStats.builder()
                    .hitCount(stats.hitCount())
                    .missCount(stats.missCount())
                    .hitRate(stats.hitRate())
                    .evictionCount(stats.evictionCount())
                    .estimatedSize(cache.estimatedSize())
                    .build());
        }

        return AnalyticsCacheMetricsSnapshot.builder()
                .cacheEnabled(properties.isEnabled())
                .generationRegistryEntries(generationRegistry.estimatedSize())
                .loadSuccessCount(loadSuccessCount.get())
                .loadFailureCount(loadFailureCount.get())
                .totalLoadDurationMs(totalLoadDurationNanos.get() / 1_000_000L)
                .cacheInfrastructureErrorCount(cacheErrorCount.get())
                .dbFallbackCount(dbFallbackCount.get())
                .invalidationEventCount(invalidationListener.getInvalidationEventCount())
                .invalidationFailureCount(invalidationListener.getInvalidationFailureCount())
                .tiers(tierStatsMap)
                .build();
    }

    private static final class LoaderExecutionException extends RuntimeException {
        private final RuntimeException original;

        private LoaderExecutionException(RuntimeException original) {
            super(original);
            this.original = original;
        }

        private RuntimeException getOriginal() {
            return original;
        }
    }
}
