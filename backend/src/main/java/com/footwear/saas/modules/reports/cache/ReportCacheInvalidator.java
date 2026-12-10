package com.footwear.saas.modules.reports.cache;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.EnumSet;

@Component
public class ReportCacheInvalidator {

    private final ApplicationEventPublisher eventPublisher;

    public ReportCacheInvalidator(ApplicationEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
    }

    public void invalidateAfterCommit(String tenantId, CacheDomain... domains) {
        if (tenantId == null || tenantId.isBlank() || domains == null || domains.length == 0) {
            return;
        }
        eventPublisher.publishEvent(new ReportCacheInvalidationEvent(tenantId, EnumSet.copyOf(Arrays.asList(domains))));
    }
}
