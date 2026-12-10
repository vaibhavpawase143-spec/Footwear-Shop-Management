package com.footwear.saas.modules.reports.cache;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Rotates tenant/domain generation tokens ONLY after the mutating database transaction commits.
 * Rolled-back transactions never invalidate analytics caches.
 */
@Component
public class ReportCacheInvalidationListener {

    private static final Logger log = LoggerFactory.getLogger(ReportCacheInvalidationListener.class);

    private final TenantDomainGenerationRegistry generationRegistry;
    private final AtomicLong invalidationEventCount = new AtomicLong(0);
    private final AtomicLong invalidationFailureCount = new AtomicLong(0);

    public ReportCacheInvalidationListener(TenantDomainGenerationRegistry generationRegistry) {
        this.generationRegistry = generationRegistry;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = false)
    public void onReportDataCommitted(ReportCacheInvalidationEvent event) {
        invalidateNow(event.tenantId(), event.affectedDomains());
    }

    /**
     * Explicit invalidation helper for genuinely non-transactional write paths after persistent success.
     */
    public void invalidateNow(String tenantId, Set<CacheDomain> domains) {
        try {
            generationRegistry.rotateTokens(tenantId, domains);
            if (!"PLATFORM".equals(tenantId)) {
                generationRegistry.rotateTokens("PLATFORM", domains);
            }
            invalidationEventCount.incrementAndGet();
        } catch (Exception e) {
            invalidationFailureCount.incrementAndGet();
            log.error("Analytics cache invalidation failed for tenant {}", tenantId, e);
        }
    }

    public long getInvalidationEventCount() {
        return invalidationEventCount.get();
    }

    public long getInvalidationFailureCount() {
        return invalidationFailureCount.get();
    }
}
