package com.footwear.saas.modules.reports.cache;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.cache.analytics")
@Getter
@Setter
public class AnalyticsCacheProperties {

    private boolean enabled = true;
    private long realtimeTtlSeconds = 60;
    private long operationalTtlSeconds = 30;
    private long historicalTtlMinutes = 30;
    private long gstCurrentTtlSeconds = 60;
    private long gstHistoricalTtlMinutes = 15;
    private long maxEntriesPerTier = 1000;
    private long maxGenerationEntries = 5000;
    private boolean recordStats = true;
}
