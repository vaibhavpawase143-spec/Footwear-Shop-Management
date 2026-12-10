package com.footwear.saas.modules.reports.cache;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Bounded Caffeine-backed registry mapping (tenantId, CacheDomain) to non-reusable UUID generation tokens.
 * Eviction of a generation record causes a safe cache miss with a fresh UUID rather than serving stale data.
 */
@Component
public class TenantDomainGenerationRegistry {

    private final Cache<String, String> generationTokens;

    public TenantDomainGenerationRegistry(AnalyticsCacheProperties properties) {
        long maxEntries = Math.max(100, properties.getMaxGenerationEntries());
        this.generationTokens = Caffeine.newBuilder()
                .maximumSize(maxEntries)
                .build();
    }

    public String getToken(String tenantId, CacheDomain domain) {
        String key = buildRegistryKey(tenantId, domain);
        return generationTokens.get(key, k -> UUID.randomUUID().toString());
    }

    public void rotateTokens(String tenantId, Set<CacheDomain> domains) {
        if (tenantId == null || tenantId.isBlank() || domains == null || domains.isEmpty()) {
            return;
        }
        for (CacheDomain domain : domains) {
            generationTokens.put(buildRegistryKey(tenantId, domain), UUID.randomUUID().toString());
        }
    }

    public String buildDomainVersionsSegment(String tenantId, Set<CacheDomain> domains) {
        if (domains == null || domains.isEmpty()) {
            return "NONE";
        }
        return domains.stream()
                .sorted(Comparator.comparing(Enum::name))
                .map(d -> d.name() + "=" + getToken(tenantId, d))
                .collect(Collectors.joining(","));
    }

    public long estimatedSize() {
        return generationTokens.estimatedSize();
    }

    public void cleanUp() {
        generationTokens.cleanUp();
    }

    private static String buildRegistryKey(String tenantId, CacheDomain domain) {
        return tenantId + ":" + domain.name();
    }
}
