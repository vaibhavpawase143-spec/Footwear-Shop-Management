package com.footwear.saas.modules.reports.cache;

import java.util.Set;

public record ReportCacheInvalidationEvent(String tenantId, Set<CacheDomain> affectedDomains) {
}
