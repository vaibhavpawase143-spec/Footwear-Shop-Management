package com.footwear.saas.modules.reports.cache;

import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.reports.dto.*;
import com.footwear.saas.modules.locations.dto.LocationDtos.StockTransferSummaryDto;
import com.footwear.saas.modules.locations.service.LocationService;
import com.footwear.saas.modules.locations.service.StockTransferService;
import com.footwear.saas.modules.reports.service.BusinessPerformanceScoreService;
import com.footwear.saas.modules.reports.service.CustomReportBuilderService;
import com.footwear.saas.modules.reports.service.LocationConsolidationService;
import com.footwear.saas.modules.reports.service.OperationalAlertService;
import com.footwear.saas.modules.reports.service.PlatformConsolidationService;
import com.footwear.saas.modules.reports.service.ReportsAnalyticsService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.*;

/**
 * Authorization-first caching facade for read-only analytics dashboard endpoints.
 * Validates tenant/role/staff permissions BEFORE cache lookup, builds tenant/user-scoped SHA-256 keys,
 * and delegates to AnalyticsCacheService. Export and EOD paths bypass this facade completely.
 */
@Service
public class CachedAnalyticsFacade {

    private final ReportsAnalyticsService analyticsService;
    private final CustomReportBuilderService customReportBuilderService;
    private final BusinessPerformanceScoreService scoreService;
    private final PlatformConsolidationService platformConsolidationService;
    private final OperationalAlertService operationalAlertService;
    private final LocationConsolidationService locationConsolidationService;
    private final LocationService locationService;
    private final StockTransferService stockTransferService;
    private final AnalyticsCacheService cacheService;
    private final AnalyticsCacheKeyBuilder keyBuilder;
    private final Clock clock;

    public CachedAnalyticsFacade(
            ReportsAnalyticsService analyticsService,
            CustomReportBuilderService customReportBuilderService,
            BusinessPerformanceScoreService scoreService,
            PlatformConsolidationService platformConsolidationService,
            OperationalAlertService operationalAlertService,
            LocationConsolidationService locationConsolidationService,
            LocationService locationService,
            StockTransferService stockTransferService,
            AnalyticsCacheService cacheService,
            AnalyticsCacheKeyBuilder keyBuilder,
            Clock clock
    ) {
        this.analyticsService = analyticsService;
        this.customReportBuilderService = customReportBuilderService;
        this.scoreService = scoreService;
        this.platformConsolidationService = platformConsolidationService;
        this.operationalAlertService = operationalAlertService;
        this.locationConsolidationService = locationConsolidationService;
        this.locationService = locationService;
        this.stockTransferService = stockTransferService;
        this.cacheService = cacheService;
        this.keyBuilder = keyBuilder;
        this.clock = clock;
    }

    public List<BusinessPerformanceScoreDto> get30DayScoreHistory(String tenantId, UserPrincipal principal) {
        String key = keyBuilder.buildKey(tenantId, "score_history", principal, EnumSet.of(CacheDomain.SCORE), Map.of());
        return cacheService.getOrLoad(AnalyticsCacheService.TIER_HISTORICAL, key,
                () -> scoreService.get30DayHistory(tenantId));
    }

    public SalesOverviewDto getSalesOverview(String tenantId, Instant start, Instant end, UserPrincipal principal) {
        return getSalesOverview(tenantId, start, end, null, principal);
    }

    public SalesOverviewDto getSalesOverview(String tenantId, Instant start, Instant end, Long locationId, UserPrincipal principal) {
        analyticsService.validateSalesAccess(tenantId, principal);
        Long effectiveLocationId = resolveAndValidateStaffLocationScope(tenantId, locationId, principal);
        String locationScope = effectiveLocationId != null ? "LOC:" + effectiveLocationId : "LOC_ALL";
        String tier = selectSalesTier(end);
        Map<String, Object> params = dateParams(start, end);
        if (effectiveLocationId != null) {
            params.put("locationId", effectiveLocationId);
        }
        String key = keyBuilder.buildKey(tenantId, "sales_overview", principal, locationScope,
                EnumSet.of(CacheDomain.SALES, CacheDomain.RETURNS, CacheDomain.LOCATIONS, CacheDomain.PERMISSIONS),
                params);
        final Long resolvedLocId = effectiveLocationId;
        return cacheService.getOrLoad(tier, key,
                () -> analyticsService.generateSalesOverview(tenantId, start, end, resolvedLocId));
    }

    public ComparativeSalesOverviewDto getSalesComparison(String tenantId, Instant start, Instant end, String mode, UserPrincipal principal) {
        return getSalesComparison(tenantId, start, end, mode, null, principal);
    }

    public ComparativeSalesOverviewDto getSalesComparison(String tenantId, Instant start, Instant end, String mode, Long locationId, UserPrincipal principal) {
        analyticsService.validateSalesAccess(tenantId, principal);
        Long effectiveLocationId = resolveAndValidateStaffLocationScope(tenantId, locationId, principal);
        String locationScope = effectiveLocationId != null ? "LOC:" + effectiveLocationId : "LOC_ALL";
        String tier = selectSalesTier(end);
        Map<String, Object> params = dateParams(start, end);
        params.put("comparisonMode", mode != null ? mode : "PREVIOUS_PERIOD");
        if (effectiveLocationId != null) {
            params.put("locationId", effectiveLocationId);
        }
        String key = keyBuilder.buildKey(tenantId, "sales_comparison", principal, locationScope,
                EnumSet.of(CacheDomain.SALES, CacheDomain.RETURNS, CacheDomain.LOCATIONS, CacheDomain.PERMISSIONS),
                params);
        final Long resolvedLocId = effectiveLocationId;
        return cacheService.getOrLoad(tier, key,
                () -> analyticsService.generateComparativeSalesOverview(tenantId, start, end, mode, resolvedLocId));
    }

    public StaffPerformanceReportDto getStaffPerformanceReport(String tenantId, Instant start, Instant end, UserPrincipal principal) {
        // Note: generateStaffPerformanceReport enforces staff vs owner visibility inside service;
        // validating sales access + including principal scope in key prevents cross-staff/owner sharing.
        analyticsService.validateSalesAccess(tenantId, principal);
        String tier = selectSalesTier(end);
        String key = keyBuilder.buildKey(tenantId, "staff_performance", principal,
                EnumSet.of(CacheDomain.SALES, CacheDomain.RETURNS, CacheDomain.PERMISSIONS),
                dateParams(start, end));
        return cacheService.getOrLoad(tier, key,
                () -> analyticsService.generateStaffPerformanceReport(tenantId, start, end, principal));
    }

    public List<SalesTrendItemDto> getSalesTrend(String tenantId, Instant start, Instant end, UserPrincipal principal) {
        return getSalesTrend(tenantId, start, end, null, principal);
    }

    public List<SalesTrendItemDto> getSalesTrend(String tenantId, Instant start, Instant end, Long locationId, UserPrincipal principal) {
        analyticsService.validateSalesAccess(tenantId, principal);
        Long effectiveLocationId = resolveAndValidateStaffLocationScope(tenantId, locationId, principal);
        String locationScope = effectiveLocationId != null ? "LOC:" + effectiveLocationId : "LOC_ALL";
        String tier = selectSalesTier(end);
        Map<String, Object> params = dateParams(start, end);
        if (effectiveLocationId != null) {
            params.put("locationId", effectiveLocationId);
        }
        String key = keyBuilder.buildKey(tenantId, "sales_trend", principal, locationScope,
                EnumSet.of(CacheDomain.SALES, CacheDomain.LOCATIONS, CacheDomain.PERMISSIONS),
                params);
        final Long resolvedLocId = effectiveLocationId;
        return cacheService.getOrLoad(tier, key,
                () -> analyticsService.generateSalesTrend(tenantId, start, end, resolvedLocId));
    }

    public List<HourlyRushItemDto> getHourlyRush(String tenantId, Instant start, Instant end, UserPrincipal principal) {
        return getHourlyRush(tenantId, start, end, null, principal);
    }

    public List<HourlyRushItemDto> getHourlyRush(String tenantId, Instant start, Instant end, Long locationId, UserPrincipal principal) {
        analyticsService.validateSalesAccess(tenantId, principal);
        Long effectiveLocationId = resolveAndValidateStaffLocationScope(tenantId, locationId, principal);
        String locationScope = effectiveLocationId != null ? "LOC:" + effectiveLocationId : "LOC_ALL";
        String tier = selectSalesTier(end);
        Map<String, Object> params = dateParams(start, end);
        if (effectiveLocationId != null) {
            params.put("locationId", effectiveLocationId);
        }
        String key = keyBuilder.buildKey(tenantId, "hourly_rush", principal, locationScope,
                EnumSet.of(CacheDomain.SALES, CacheDomain.LOCATIONS, CacheDomain.PERMISSIONS),
                params);
        final Long resolvedLocId = effectiveLocationId;
        return cacheService.getOrLoad(tier, key,
                () -> analyticsService.generateHourlyRush(tenantId, start, end, resolvedLocId));
    }

    public Page<ProductSalesDto> getProductSales(String tenantId, Instant start, Instant end, Pageable pageable, UserPrincipal principal) {
        return getProductSales(tenantId, start, end, pageable, null, principal);
    }

    public Page<ProductSalesDto> getProductSales(String tenantId, Instant start, Instant end, Pageable pageable, Long locationId, UserPrincipal principal) {
        analyticsService.validateSalesAccess(tenantId, principal);
        Long effectiveLocationId = resolveAndValidateStaffLocationScope(tenantId, locationId, principal);
        String locationScope = effectiveLocationId != null ? "LOC:" + effectiveLocationId : "LOC_ALL";
        String tier = selectSalesTier(end);
        Map<String, Object> params = dateParams(start, end);
        params.put("page", pageable != null ? pageable.getPageNumber() : 0);
        params.put("size", pageable != null ? pageable.getPageSize() : 20);
        params.put("sort", pageable != null ? pageable.getSort().toString() : "UNSORTED");
        if (effectiveLocationId != null) {
            params.put("locationId", effectiveLocationId);
        }
        String key = keyBuilder.buildKey(tenantId, "product_sales", principal, locationScope,
                EnumSet.of(CacheDomain.SALES, CacheDomain.CATALOG, CacheDomain.LOCATIONS, CacheDomain.PERMISSIONS),
                params);
        final Long resolvedLocId = effectiveLocationId;
        return cacheService.getOrLoad(tier, key,
                () -> analyticsService.generateProductSales(tenantId, start, end, pageable, resolvedLocId));
    }

    public List<ProductVelocityDto> getProductVelocity(String tenantId, Instant start, Instant end, UserPrincipal principal) {
        analyticsService.validateSalesAccess(tenantId, principal);
        String tier = selectSalesTier(end);
        String key = keyBuilder.buildKey(tenantId, "product_velocity", principal,
                EnumSet.of(CacheDomain.SALES, CacheDomain.RETURNS, CacheDomain.INVENTORY, CacheDomain.CATALOG, CacheDomain.PERMISSIONS),
                dateParams(start, end));
        return cacheService.getOrLoad(tier, key,
                () -> analyticsService.generateProductVelocity(tenantId, start, end));
    }

    public BrandCategoryContributionDto getBrandCategoryContribution(String tenantId, Instant start, Instant end, UserPrincipal principal) {
        return getBrandCategoryContribution(tenantId, start, end, null, principal);
    }

    public BrandCategoryContributionDto getBrandCategoryContribution(String tenantId, Instant start, Instant end, Long locationId, UserPrincipal principal) {
        analyticsService.validateSalesAccess(tenantId, principal);
        if (start != null && end != null && start.isAfter(end)) {
            throw new IllegalArgumentException("startDate cannot be after endDate");
        }
        Long effectiveLocationId = resolveAndValidateStaffLocationScope(tenantId, locationId, principal);
        String locationScope = effectiveLocationId != null ? "LOC:" + effectiveLocationId : "LOC_ALL";
        String tier = selectSalesTier(end);
        Map<String, Object> params = dateParams(start, end);
        if (effectiveLocationId != null) {
            params.put("locationId", effectiveLocationId);
        }
        String key = keyBuilder.buildKey(tenantId, "catalog_contribution", principal, locationScope,
                EnumSet.of(CacheDomain.SALES, CacheDomain.RETURNS, CacheDomain.CATALOG, CacheDomain.LOCATIONS, CacheDomain.PERMISSIONS),
                params);
        final Long resolvedLocId = effectiveLocationId;
        return cacheService.getOrLoad(tier, key,
                () -> analyticsService.generateBrandCategoryContribution(tenantId, start, end, resolvedLocId));
    }

    public CustomerUdhariSummaryDto getCustomerUdhariSummary(String tenantId, UserPrincipal principal) {
        String key = keyBuilder.buildKey(tenantId, "udhari_summary", principal,
                EnumSet.of(CacheDomain.LEDGER, CacheDomain.SALES),
                Map.of());
        return cacheService.getOrLoad(AnalyticsCacheService.TIER_OPERATIONAL, key,
                () -> analyticsService.generateCustomerUdhariSummary(tenantId));
    }

    public InventorySummaryDto getInventorySummary(String tenantId, UserPrincipal principal) {
        return getInventorySummary(tenantId, null, principal);
    }

    public InventorySummaryDto getInventorySummary(String tenantId, Long locationId, UserPrincipal principal) {
        Long effectiveLocationId = resolveAndValidateStaffLocationScope(tenantId, locationId, principal);
        String locationScope = effectiveLocationId != null ? "LOC:" + effectiveLocationId : "LOC_ALL";
        Map<String, Object> params = new LinkedHashMap<>();
        if (effectiveLocationId != null) {
            params.put("locationId", effectiveLocationId);
        }
        String key = keyBuilder.buildKey(tenantId, "inventory_summary", principal, locationScope,
                EnumSet.of(CacheDomain.INVENTORY, CacheDomain.CATALOG, CacheDomain.LOCATIONS, CacheDomain.PERMISSIONS),
                params);
        final Long resolvedLocId = effectiveLocationId;
        return cacheService.getOrLoad(AnalyticsCacheService.TIER_OPERATIONAL, key,
                () -> analyticsService.generateInventorySummary(tenantId, resolvedLocId));
    }

    public Long resolveAndValidateStaffLocationScope(String tenantId, Long requestedLocationId, UserPrincipal principal) {
        return locationService.resolveOptionalLocationForUser(tenantId, requestedLocationId, principal);
    }

    public GstAnalyticsDto getGstAnalytics(String tenantId, Instant start, Instant end, UserPrincipal principal) {
        boolean historical = keyBuilder.isHistoricalRange(end, clock.instant());
        String tier = historical ? AnalyticsCacheService.TIER_GST_HISTORICAL : AnalyticsCacheService.TIER_GST_CURRENT;
        String key = keyBuilder.buildKey(tenantId, "gst_overview", principal,
                EnumSet.of(CacheDomain.GST, CacheDomain.SALES, CacheDomain.RETURNS),
                dateParams(start, end));
        return cacheService.getOrLoad(tier, key,
                () -> analyticsService.generateGstAnalytics(tenantId, start, end));
    }

    public CustomReportResultDto runCustomReportPreview(String tenantId, CustomReportQueryDto query, UserPrincipal principal) {
        // 1. Authorization BEFORE cache lookup
        customReportBuilderService.validateBuilderAccess(tenantId, principal);
        CustomReportQueryDto safeQuery = query != null ? query : new CustomReportQueryDto();

        // 2. Validate dimensions, metrics & resolve Asia/Kolkata preset date bounds BEFORE key construction
        List<CustomReportDimension> dims = customReportBuilderService.parseAndValidateDimensions(safeQuery.getDimensions());
        DateGroupingInterval interval = DateGroupingInterval.fromString(safeQuery.getDateGrouping());
        CustomReportBuilderService.DateRangeBoundaries boundaries = customReportBuilderService.computeDateBoundaries(safeQuery);
        Set<CustomReportMetric> metrics = customReportBuilderService.parseAndValidateMetrics(safeQuery.getMetrics(), dims);

        EnumSet<CacheDomain> domains = EnumSet.of(CacheDomain.SALES, CacheDomain.PERMISSIONS);
        if (dims.contains(CustomReportDimension.BRAND) || dims.contains(CustomReportDimension.CATEGORY)) {
            domains.add(CacheDomain.CATALOG);
        }

        Map<String, Object> params = new LinkedHashMap<>();
        params.put("startInstant", boundaries.startInstant());
        params.put("endInstant", boundaries.endInstant());
        params.put("dimensions", dims.stream().map(Enum::name).toList());
        params.put("metrics", metrics.stream().map(Enum::name).toList());
        params.put("dateGrouping", interval.name());
        params.put("page", safeQuery.getPage() != null ? Math.max(0, safeQuery.getPage()) : 0);
        params.put("size", safeQuery.getSize() != null ? Math.min(CustomReportBuilderService.MAX_PAGE_SIZE, Math.max(1, safeQuery.getSize())) : 50);
        params.put("sortBy", safeQuery.getSortBy());
        params.put("sortDirection", safeQuery.getSortDirection());
        params.put("chartType", safeQuery.getChartType());
        params.put("name", safeQuery.getName());

        String tier = selectSalesTier(boundaries.endInstant());
        String key = keyBuilder.buildKey(tenantId, "custom_preview", principal, domains, params);
        return cacheService.getOrLoad(tier, key,
                () -> customReportBuilderService.runCustomReport(tenantId, safeQuery, principal));
    }

    public AnalyticsCacheMetricsSnapshot getCacheMetricsSnapshot() {
        return cacheService.getMetricsSnapshot();
    }

    public PlatformConsolidationDto getPlatformConsolidation(
            Instant startDate,
            Instant endDate,
            List<String> tenantIds,
            String sortBy,
            String sortDirection,
            int page,
            int size,
            UserPrincipal principal
    ) {
        boolean isSuperAdmin = principal != null && principal.getAuthorities().stream()
                .anyMatch(a -> "ROLE_SUPER_ADMIN".equals(a.getAuthority()));
        if (!isSuperAdmin) {
            throw new AccessDeniedException("Platform consolidation is restricted to SUPER_ADMIN");
        }

        Instant[] bounds = platformConsolidationService.resolveBoundaries(startDate, endDate);
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("startInstant", bounds[0]);
        params.put("endInstant", bounds[1]);
        params.put("tenantIds", tenantIds != null ? tenantIds : Collections.emptyList());
        params.put("sortBy", sortBy != null ? sortBy : "netBilling");
        params.put("sortDirection", sortDirection != null ? sortDirection : "DESC");
        params.put("page", Math.max(0, page));
        params.put("size", Math.min(PlatformConsolidationService.MAX_PAGE_SIZE, Math.max(1, size)));

        String key = keyBuilder.buildKey(
                "PLATFORM",
                "platform_consolidation",
                principal,
                EnumSet.of(CacheDomain.SALES, CacheDomain.RETURNS, CacheDomain.INVENTORY, CacheDomain.LEDGER),
                params
        );
        return cacheService.getOrLoad(
                AnalyticsCacheService.TIER_OPERATIONAL,
                key,
                () -> platformConsolidationService.generatePlatformConsolidation(
                        bounds[0], bounds[1], tenantIds, sortBy, sortDirection, page, size
                )
        );
    }

    public List<OperationalAlertDto> getOperationalAlerts(String tenantId, UserPrincipal principal) {
        return getOperationalAlerts(tenantId, null, principal);
    }

    public List<OperationalAlertDto> getOperationalAlerts(String tenantId, Long locationId, UserPrincipal principal) {
        if (principal == null || principal.getAuthorities().stream().noneMatch(
                a -> "ROLE_SHOP_OWNER".equals(a.getAuthority()) || "ROLE_SUPER_ADMIN".equals(a.getAuthority()))) {
            throw new AccessDeniedException("Operational alerts require SHOP_OWNER or SUPER_ADMIN role");
        }
        String locationScope = locationId != null ? "LOC:" + locationId : "LOC_ALL";
        Map<String, Object> params = new LinkedHashMap<>();
        if (locationId != null) {
            params.put("locationId", locationId);
        }
        String key = keyBuilder.buildKey(
                tenantId,
                "operational_alerts",
                principal,
                locationScope,
                EnumSet.of(CacheDomain.SALES, CacheDomain.RETURNS, CacheDomain.INVENTORY, CacheDomain.LEDGER, CacheDomain.LOCATIONS, CacheDomain.PERMISSIONS),
                params
        );
        return cacheService.getOrLoad(
                AnalyticsCacheService.TIER_OPERATIONAL,
                key,
                () -> operationalAlertService.generateAlerts(tenantId, locationId)
        );
    }

    public LocationConsolidationDto getLocationConsolidation(
            String tenantId,
            Instant startDate,
            Instant endDate,
            Long locationId,
            UserPrincipal principal
    ) {
        analyticsService.validateSalesAccess(tenantId, principal);
        Long effectiveLocationId = locationId;
        boolean isOwnerOrAdmin = principal != null && principal.getAuthorities().stream()
                .anyMatch(a -> "ROLE_SHOP_OWNER".equals(a.getAuthority()) || "ROLE_SUPER_ADMIN".equals(a.getAuthority()));
        if (!isOwnerOrAdmin && principal != null) {
            Long assignedLocationId = locationService.resolveAssignedLocationId(tenantId, principal.getId());
            if (assignedLocationId != null) {
                if (locationId != null && !locationId.equals(assignedLocationId)) {
                    throw new AccessDeniedException("Staff is restricted to assigned location ID: " + assignedLocationId);
                }
                effectiveLocationId = assignedLocationId;
            }
        }
        String locationScope = effectiveLocationId != null ? "LOC:" + effectiveLocationId : "LOC_ALL";
        Map<String, Object> params = dateParams(startDate, endDate);
        params.put("locationId", effectiveLocationId);
        String key = keyBuilder.buildKey(
                tenantId,
                "location_consolidation",
                principal,
                locationScope,
                EnumSet.of(CacheDomain.SALES, CacheDomain.RETURNS, CacheDomain.INVENTORY, CacheDomain.LOCATIONS, CacheDomain.TRANSFERS, CacheDomain.PERMISSIONS),
                params
        );
        final Long resolvedLocId = effectiveLocationId;
        return cacheService.getOrLoad(
                AnalyticsCacheService.TIER_OPERATIONAL,
                key,
                () -> locationConsolidationService.generateConsolidation(tenantId, startDate, endDate, resolvedLocId)
        );
    }

    public StockTransferSummaryDto getStockTransferSummary(String tenantId, Long locationId, UserPrincipal principal) {
        analyticsService.validateSalesAccess(tenantId, principal);
        Long effectiveLocationId = resolveAndValidateStaffLocationScope(tenantId, locationId, principal);
        String locationScope = effectiveLocationId != null ? "LOC:" + effectiveLocationId : "LOC_ALL";
        Map<String, Object> params = new LinkedHashMap<>();
        if (effectiveLocationId != null) {
            params.put("locationId", effectiveLocationId);
        }
        String key = keyBuilder.buildKey(
                tenantId,
                "stock_transfers_summary",
                principal,
                locationScope,
                EnumSet.of(CacheDomain.TRANSFERS, CacheDomain.LOCATIONS, CacheDomain.PERMISSIONS),
                params
        );
        final Long resolvedLocId = effectiveLocationId;
        return cacheService.getOrLoad(
                AnalyticsCacheService.TIER_OPERATIONAL,
                key,
                () -> stockTransferService.generateTransferSummary(tenantId, resolvedLocId)
        );
    }

    private String selectSalesTier(Instant endDate) {
        return keyBuilder.isHistoricalRange(endDate, clock.instant())
                ? AnalyticsCacheService.TIER_HISTORICAL
                : AnalyticsCacheService.TIER_REALTIME;
    }

    private Map<String, Object> dateParams(Instant start, Instant end) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("startDate", start);
        map.put("endDate", end);
        return map;
    }
}
