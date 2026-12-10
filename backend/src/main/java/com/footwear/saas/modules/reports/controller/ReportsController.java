package com.footwear.saas.modules.reports.controller;

import com.footwear.saas.common.response.ApiResponse;
import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.locations.dto.LocationDtos.StockTransferSummaryDto;
import com.footwear.saas.modules.reports.cache.AnalyticsCacheMetricsSnapshot;
import com.footwear.saas.modules.reports.cache.CachedAnalyticsFacade;
import com.footwear.saas.modules.reports.dto.*;
import com.footwear.saas.modules.reports.entity.SavedReport;
import com.footwear.saas.modules.reports.entity.ScheduledReport;
import com.footwear.saas.modules.reports.service.BusinessPerformanceScoreService;
import com.footwear.saas.modules.reports.service.CustomReportBuilderService;
import com.footwear.saas.modules.reports.service.ReportsAnalyticsService;
import com.footwear.saas.modules.reports.service.ScheduledReportExecutionService;
import com.footwear.saas.modules.reports.service.ScheduledReportService;
import com.footwear.saas.modules.reports.export.ReportExportService;
import com.footwear.saas.multitenancy.TenantContext;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/v1/reports")
public class ReportsController {

    private final ReportsAnalyticsService analyticsService;
    private final BusinessPerformanceScoreService scoreService;
    private final CustomReportBuilderService customReportBuilderService;
    private final ScheduledReportService scheduledReportService;
    private final ScheduledReportExecutionService scheduledReportExecutionService;
    private final ReportExportService reportExportService;
    private final CachedAnalyticsFacade cachedAnalyticsFacade;

    public ReportsController(
            ReportsAnalyticsService analyticsService,
            BusinessPerformanceScoreService scoreService,
            CustomReportBuilderService customReportBuilderService,
            ScheduledReportService scheduledReportService,
            ScheduledReportExecutionService scheduledReportExecutionService,
            ReportExportService reportExportService,
            CachedAnalyticsFacade cachedAnalyticsFacade
    ) {
        this.analyticsService = analyticsService;
        this.scoreService = scoreService;
        this.customReportBuilderService = customReportBuilderService;
        this.scheduledReportService = scheduledReportService;
        this.scheduledReportExecutionService = scheduledReportExecutionService;
        this.reportExportService = reportExportService;
        this.cachedAnalyticsFacade = cachedAnalyticsFacade;
    }

    private String requireTenant() {
        String tenantId = TenantContext.getTenantId();
        if (tenantId == null || tenantId.isBlank()) {
            throw new AccessDeniedException("Tenant context is required");
        }
        return tenantId;
    }

    // =========================================================================
    // 1. BUSINESS PERFORMANCE SCORE
    // =========================================================================

    @GetMapping("/score")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<BusinessPerformanceScoreDto>> getPerformanceScore() {
        String tenantId = requireTenant();
        BusinessPerformanceScoreDto score = scoreService.getLatestScore(tenantId);
        return ResponseEntity.ok(ApiResponse.ok(score));
    }

    @GetMapping("/score/history")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<BusinessPerformanceScoreDto>>> getScoreHistory(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = requireTenant();
        List<BusinessPerformanceScoreDto> history = cachedAnalyticsFacade.get30DayScoreHistory(tenantId, principal);
        return ResponseEntity.ok(ApiResponse.ok(history));
    }

    // =========================================================================
    // 2. DEDICATED ANALYTICAL APIS
    // =========================================================================

    @GetMapping("/sales/overview")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<SalesOverviewDto>> getSalesOverview(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant endDate,
            @RequestParam(required = false) Long locationId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = requireTenant();
        SalesOverviewDto overview = cachedAnalyticsFacade.getSalesOverview(tenantId, startDate, endDate, locationId, principal);
        return ResponseEntity.ok(ApiResponse.ok(overview));
    }

    @GetMapping("/sales/comparison")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ComparativeSalesOverviewDto>> getSalesComparison(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant endDate,
            @RequestParam(defaultValue = "PREVIOUS_PERIOD") String comparisonMode,
            @RequestParam(required = false) Long locationId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = requireTenant();
        ComparativeSalesOverviewDto comparison = cachedAnalyticsFacade.getSalesComparison(
                tenantId, startDate, endDate, comparisonMode, locationId, principal
        );
        return ResponseEntity.ok(ApiResponse.ok(comparison));
    }

    @GetMapping("/sales/salesperson-performance")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<StaffPerformanceReportDto>> getSalespersonPerformance(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant endDate,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = requireTenant();
        StaffPerformanceReportDto report = cachedAnalyticsFacade.getStaffPerformanceReport(
                tenantId, startDate, endDate, principal
        );
        return ResponseEntity.ok(ApiResponse.ok(report));
    }

    @GetMapping("/sales/trend")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<SalesTrendItemDto>>> getSalesTrend(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant endDate,
            @RequestParam(required = false) Long locationId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = requireTenant();
        List<SalesTrendItemDto> trend = cachedAnalyticsFacade.getSalesTrend(tenantId, startDate, endDate, locationId, principal);
        return ResponseEntity.ok(ApiResponse.ok(trend));
    }

    @GetMapping("/sales/hourly-rush")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<HourlyRushItemDto>>> getHourlyRush(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant endDate,
            @RequestParam(required = false) Long locationId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = requireTenant();
        List<HourlyRushItemDto> rush = cachedAnalyticsFacade.getHourlyRush(tenantId, startDate, endDate, locationId, principal);
        return ResponseEntity.ok(ApiResponse.ok(rush));
    }

    @GetMapping("/sales/products")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Page<ProductSalesDto>>> getProductSales(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant endDate,
            @RequestParam(required = false) Long locationId,
            @PageableDefault(size = 20, sort = "unitsSold", direction = Sort.Direction.DESC) Pageable pageable,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = requireTenant();
        Page<ProductSalesDto> page = cachedAnalyticsFacade.getProductSales(tenantId, startDate, endDate, pageable, locationId, principal);
        return ResponseEntity.ok(ApiResponse.ok(page));
    }

    @GetMapping("/sales/velocity")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<ProductVelocityDto>>> getProductVelocity(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant endDate,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = requireTenant();
        List<ProductVelocityDto> velocity = cachedAnalyticsFacade.getProductVelocity(tenantId, startDate, endDate, principal);
        return ResponseEntity.ok(ApiResponse.ok(velocity));
    }

    @GetMapping("/catalog/contribution")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<BrandCategoryContributionDto>> getCatalogContribution(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant endDate,
            @RequestParam(required = false) Long locationId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = requireTenant();
        BrandCategoryContributionDto contribution = cachedAnalyticsFacade.getBrandCategoryContribution(
                tenantId, startDate, endDate, locationId, principal
        );
        return ResponseEntity.ok(ApiResponse.ok(contribution));
    }

    @GetMapping("/payments/register-eod")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<RegisterEodDto>> getRegisterEod(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant endDate,
            @RequestParam(required = false) Long locationId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = requireTenant();
        Long effectiveLocId = cachedAnalyticsFacade.resolveAndValidateStaffLocationScope(tenantId, locationId, principal);
        RegisterEodDto eod = analyticsService.generateRegisterEod(tenantId, startDate, endDate, effectiveLocId, principal);
        return ResponseEntity.ok(ApiResponse.ok(eod));
    }

    @GetMapping("/udhari/summary")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<CustomerUdhariSummaryDto>> getCustomerUdhariSummary(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = requireTenant();
        CustomerUdhariSummaryDto summary = cachedAnalyticsFacade.getCustomerUdhariSummary(tenantId, principal);
        return ResponseEntity.ok(ApiResponse.ok(summary));
    }

    @GetMapping("/inventory/summary")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<InventorySummaryDto>> getInventorySummary(
            @RequestParam(required = false) Long locationId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = requireTenant();
        InventorySummaryDto summary = cachedAnalyticsFacade.getInventorySummary(tenantId, locationId, principal);
        return ResponseEntity.ok(ApiResponse.ok(summary));
    }

    @GetMapping("/gst/overview")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<GstAnalyticsDto>> getGstOverview(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant endDate,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = requireTenant();
        GstAnalyticsDto gst = cachedAnalyticsFacade.getGstAnalytics(tenantId, startDate, endDate, principal);
        return ResponseEntity.ok(ApiResponse.ok(gst));
    }

    @GetMapping("/purchases/payable-aging")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<PayableAgingAndExpenseDtos.SupplierPayableAgingDto>> getSupplierPayableAging(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = requireTenant();
        return ResponseEntity.ok(ApiResponse.ok(analyticsService.generateSupplierPayableAging(tenantId, principal)));
    }

    @GetMapping("/expenses/category-breakdown")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<PayableAgingAndExpenseDtos.ExpenseCategoryBreakdownDto>> getExpenseCategoryBreakdown(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) java.time.LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) java.time.LocalDate endDate,
            @RequestParam(required = false) Long locationId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = requireTenant();
        Long effectiveLocId = cachedAnalyticsFacade.resolveAndValidateStaffLocationScope(tenantId, locationId, principal);
        return ResponseEntity.ok(ApiResponse.ok(
                analyticsService.generateExpenseCategoryBreakdown(tenantId, startDate, endDate, effectiveLocId, principal)));
    }

    // =========================================================================
    // 3. BACKWARD-COMPATIBLE CATEGORY REPORT
    // =========================================================================

    @GetMapping("/categories/{category}")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<CategoryReportDto>> getCategoryReport(
            @PathVariable String category,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = requireTenant();
        CategoryReportDto report = analyticsService.generateCategoryReport(tenantId, category, principal);
        return ResponseEntity.ok(ApiResponse.ok(report));
    }

    // =========================================================================
    // 4. CUSTOM & SAVED REPORTS
    // =========================================================================

    @PostMapping("/custom/run")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<CustomReportResultDto>> runCustomReport(
            @RequestBody CustomReportQueryDto query,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = requireTenant();
        CustomReportResultDto result = cachedAnalyticsFacade.runCustomReportPreview(tenantId, query, principal);
        return ResponseEntity.ok(ApiResponse.ok(result));
    }

    @PostMapping("/custom/export")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<byte[]> exportCustomReport(
            @RequestBody CustomReportQueryDto query,
            @RequestParam(required = false, defaultValue = "EXCEL") String format,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = requireTenant();
        customReportBuilderService.validateExportAccess(tenantId, principal);
        CustomReportResultDto result = customReportBuilderService.runCustomReportForExport(tenantId, query, principal);

        boolean isPdf = "PDF".equalsIgnoreCase(format);
        byte[] bytes = isPdf
                ? reportExportService.exportCustomReportPdf(tenantId, result, principal)
                : reportExportService.exportCustomReportExcel(tenantId, result, principal);

        String filename = isPdf ? "custom_report.pdf" : "custom_report.xlsx";
        String contentType = isPdf ? "application/pdf" : "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .header(HttpHeaders.CACHE_CONTROL, "no-cache, no-store, must-revalidate")
                .contentType(MediaType.parseMediaType(contentType))
                .body(bytes);
    }

    @PostMapping("/saved")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<SavedReport>> saveReport(
            @Valid @RequestBody SaveReportRequestDto dto,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = requireTenant();
        SavedReport report = scheduledReportService.saveReport(tenantId, principal.getUsername(), dto);
        return ResponseEntity.ok(ApiResponse.ok("Report template saved successfully", report));
    }

    @GetMapping("/saved")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<SavedReport>>> getSavedReports() {
        String tenantId = requireTenant();
        List<SavedReport> list = scheduledReportService.getSavedReports(tenantId);
        return ResponseEntity.ok(ApiResponse.ok(list));
    }

    @DeleteMapping("/saved/{id}")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Void>> deleteSavedReport(@PathVariable Long id) {
        String tenantId = requireTenant();
        scheduledReportService.deleteSavedReport(tenantId, id);
        return ResponseEntity.ok(ApiResponse.ok("Saved report deleted", null));
    }

    @PostMapping("/scheduled")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ScheduledReport>> createScheduledReport(
            @Valid @RequestBody ScheduleReportRequestDto dto,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = requireTenant();
        ScheduledReport schedule = scheduledReportService.createSchedule(tenantId, principal.getUsername(), dto);
        return ResponseEntity.ok(ApiResponse.ok("Scheduled report created successfully", schedule));
    }

    @GetMapping("/scheduled")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<ScheduledReport>>> getScheduledReports() {
        String tenantId = requireTenant();
        List<ScheduledReport> list = scheduledReportService.getScheduledReports(tenantId);
        return ResponseEntity.ok(ApiResponse.ok(list));
    }

    @DeleteMapping("/scheduled/{id}")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Void>> deleteScheduledReport(@PathVariable Long id) {
        String tenantId = requireTenant();
        scheduledReportService.deleteScheduledReport(tenantId, id);
        return ResponseEntity.ok(ApiResponse.ok("Scheduled report deleted", null));
    }

    @PostMapping("/scheduled/{id}/run-now")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ScheduledReportExecutionResultDto>> runScheduledReportNow(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        requireTenant();
        ScheduledReportExecutionResultDto result = scheduledReportExecutionService.executeScheduleNow(id, principal);
        if ("SKIPPED".equals(result.getStatus())) {
            return ResponseEntity.status(409).body(ApiResponse.error(result.getMessage(), result));
        }
        return ResponseEntity.ok(ApiResponse.ok("Scheduled report executed successfully", result));
    }

    @GetMapping("/staff-permissions")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<StaffReportPermissionDto>>> getStaffPermissions() {
        String tenantId = requireTenant();
        List<StaffReportPermissionDto> list = scheduledReportService.getStaffPermissions(tenantId);
        return ResponseEntity.ok(ApiResponse.ok(list));
    }

    @PostMapping("/staff-permissions")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Void>> saveStaffPermission(@RequestBody StaffReportPermissionDto dto) {
        String tenantId = requireTenant();
        scheduledReportService.saveStaffPermission(tenantId, dto);
        return ResponseEntity.ok(ApiResponse.ok("Staff report permissions updated", null));
    }

    @GetMapping("/cache/metrics")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<AnalyticsCacheMetricsSnapshot>> getCacheMetrics() {
        requireTenant();
        return ResponseEntity.ok(ApiResponse.ok(cachedAnalyticsFacade.getCacheMetricsSnapshot()));
    }

    @GetMapping("/alerts")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<OperationalAlertDto>>> getOperationalAlerts(
            @RequestParam(required = false) Long locationId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = requireTenant();
        return ResponseEntity.ok(ApiResponse.ok(cachedAnalyticsFacade.getOperationalAlerts(tenantId, locationId, principal)));
    }

    @GetMapping("/locations/consolidation")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<LocationConsolidationDto>> getLocationConsolidation(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant endDate,
            @RequestParam(required = false) Long locationId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = requireTenant();
        return ResponseEntity.ok(ApiResponse.ok(
                cachedAnalyticsFacade.getLocationConsolidation(tenantId, startDate, endDate, locationId, principal)
        ));
    }

    @GetMapping("/locations/transfers-summary")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<StockTransferSummaryDto>> getStockTransferSummary(
            @RequestParam(required = false) Long locationId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = requireTenant();
        return ResponseEntity.ok(ApiResponse.ok(
                cachedAnalyticsFacade.getStockTransferSummary(tenantId, locationId, principal)
        ));
    }

    // =========================================================================
    // 5. PLATFORM CONSOLIDATION (SUPER_ADMIN ONLY, V28 OPTION A)
    // =========================================================================

    @GetMapping("/platform/consolidation")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<PlatformConsolidationDto>> getPlatformConsolidation(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant endDate,
            @RequestParam(required = false) List<String> tenantIds,
            @RequestParam(defaultValue = "netBilling") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDirection,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        PlatformConsolidationDto dto = cachedAnalyticsFacade.getPlatformConsolidation(
                startDate, endDate, tenantIds, sortBy, sortDirection, page, size, principal
        );
        return ResponseEntity.ok(ApiResponse.ok(dto));
    }
}
