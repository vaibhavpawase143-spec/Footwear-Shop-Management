package com.footwear.saas.modules.reports.controller;

import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.reports.export.ReportExportService;
import com.footwear.saas.modules.reports.export.ReportSecurityEvaluator;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

@RestController
@RequestMapping({"/api/v1/reports/exports", "/api/v1/reports/export"})
public class ReportExportController {

    private static final String EXCEL_CONTENT_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    private static final String PDF_CONTENT_TYPE = "application/pdf";
    private static final ZoneId ASIA_KOLKATA = ZoneId.of("Asia/Kolkata");

    private final ReportExportService exportService;
    private final ReportSecurityEvaluator securityEvaluator;

    public ReportExportController(ReportExportService exportService, ReportSecurityEvaluator securityEvaluator) {
        this.exportService = exportService;
        this.securityEvaluator = securityEvaluator;
    }

    private String getTodayDateString() {
        return LocalDate.now(ASIA_KOLKATA).toString();
    }

    private ResponseEntity<byte[]> buildResponse(byte[] content, String filename, String contentType) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .header(HttpHeaders.CACHE_CONTROL, "no-cache, no-store, must-revalidate")
                .header(HttpHeaders.PRAGMA, "no-cache")
                .header(HttpHeaders.EXPIRES, "0")
                .contentType(MediaType.parseMediaType(contentType))
                .body(content);
    }

    // =========================================================================
    // 1. SALES OVERVIEW EXPORTS
    // =========================================================================

    public ResponseEntity<byte[]> exportSalesExcel(Instant startDate, Instant endDate, UserPrincipal principal) {
        return exportSalesExcel(startDate, endDate, null, principal);
    }

    @GetMapping("/sales/excel")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<byte[]> exportSalesExcel(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant endDate,
            @RequestParam(required = false) Long locationId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = securityEvaluator.resolveAndRequireTenant(principal);
        byte[] bytes = locationId != null
                ? exportService.exportSalesExcel(tenantId, startDate, endDate, locationId, principal)
                : exportService.exportSalesExcel(tenantId, startDate, endDate, principal);
        return buildResponse(bytes, "sales_report_" + getTodayDateString() + ".xlsx", EXCEL_CONTENT_TYPE);
    }

    public ResponseEntity<byte[]> exportSalesPdf(Instant startDate, Instant endDate, UserPrincipal principal) {
        return exportSalesPdf(startDate, endDate, null, principal);
    }

    @GetMapping("/sales/pdf")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<byte[]> exportSalesPdf(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant endDate,
            @RequestParam(required = false) Long locationId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = securityEvaluator.resolveAndRequireTenant(principal);
        byte[] bytes = locationId != null
                ? exportService.exportSalesPdf(tenantId, startDate, endDate, locationId, principal)
                : exportService.exportSalesPdf(tenantId, startDate, endDate, principal);
        return buildResponse(bytes, "sales_report_" + getTodayDateString() + ".pdf", PDF_CONTENT_TYPE);
    }

    // =========================================================================
    // 2. PRODUCT & CATALOG EXPORTS
    // =========================================================================

    @GetMapping("/products/excel")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<byte[]> exportProductsExcel(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant endDate,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = securityEvaluator.resolveAndRequireTenant(principal);
        byte[] bytes = exportService.exportProductsExcel(tenantId, startDate, endDate, principal);
        return buildResponse(bytes, "product_performance_" + getTodayDateString() + ".xlsx", EXCEL_CONTENT_TYPE);
    }

    @GetMapping("/products/pdf")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<byte[]> exportProductsPdf(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant endDate,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = securityEvaluator.resolveAndRequireTenant(principal);
        byte[] bytes = exportService.exportProductsPdf(tenantId, startDate, endDate, principal);
        return buildResponse(bytes, "product_performance_" + getTodayDateString() + ".pdf", PDF_CONTENT_TYPE);
    }

    // =========================================================================
    // 3. INVENTORY EXPORTS
    // =========================================================================

    public ResponseEntity<byte[]> exportInventoryExcel(UserPrincipal principal) {
        return exportInventoryExcel(null, principal);
    }

    @GetMapping("/inventory/excel")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<byte[]> exportInventoryExcel(
            @RequestParam(required = false) Long locationId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = securityEvaluator.resolveAndRequireTenant(principal);
        byte[] bytes = locationId != null
                ? exportService.exportInventoryExcel(tenantId, locationId, principal)
                : exportService.exportInventoryExcel(tenantId, principal);
        return buildResponse(bytes, "inventory_summary_" + getTodayDateString() + ".xlsx", EXCEL_CONTENT_TYPE);
    }

    @GetMapping("/inventory/pdf")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<byte[]> exportInventoryPdf(
            @RequestParam(required = false) Long locationId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = securityEvaluator.resolveAndRequireTenant(principal);
        byte[] bytes = locationId != null
                ? exportService.exportInventoryPdf(tenantId, locationId, principal)
                : exportService.exportInventoryPdf(tenantId, principal);
        return buildResponse(bytes, "inventory_summary_" + getTodayDateString() + ".pdf", PDF_CONTENT_TYPE);
    }

    // =========================================================================
    // 4. CUSTOMER UDHARI EXPORTS (OWNER & SUPER_ADMIN ONLY)
    // =========================================================================

    @GetMapping("/udhari/excel")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<byte[]> exportUdhariExcel(@AuthenticationPrincipal UserPrincipal principal) {
        String tenantId = securityEvaluator.resolveAndRequireTenant(principal);
        byte[] bytes = exportService.exportUdhariExcel(tenantId, principal);
        return buildResponse(bytes, "customer_udhari_aging_" + getTodayDateString() + ".xlsx", EXCEL_CONTENT_TYPE);
    }

    @GetMapping("/udhari/pdf")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<byte[]> exportUdhariPdf(@AuthenticationPrincipal UserPrincipal principal) {
        String tenantId = securityEvaluator.resolveAndRequireTenant(principal);
        byte[] bytes = exportService.exportUdhariPdf(tenantId, principal);
        return buildResponse(bytes, "customer_udhari_aging_" + getTodayDateString() + ".pdf", PDF_CONTENT_TYPE);
    }

    // =========================================================================
    // 5. REGISTER EOD / CASHIER EXPORTS
    // =========================================================================

    public ResponseEntity<byte[]> exportRegisterEodExcel(Instant startDate, Instant endDate, UserPrincipal principal) {
        return exportRegisterEodExcel(startDate, endDate, null, principal);
    }

    @GetMapping("/register-eod/excel")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<byte[]> exportRegisterEodExcel(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant endDate,
            @RequestParam(required = false) Long locationId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = securityEvaluator.resolveAndRequireTenant(principal);
        byte[] bytes = locationId != null
                ? exportService.exportRegisterEodExcel(tenantId, startDate, endDate, locationId, principal)
                : exportService.exportRegisterEodExcel(tenantId, startDate, endDate, principal);
        return buildResponse(bytes, "register_eod_" + getTodayDateString() + ".xlsx", EXCEL_CONTENT_TYPE);
    }

    @GetMapping("/register-eod/pdf")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<byte[]> exportRegisterEodPdf(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant endDate,
            @RequestParam(required = false) Long locationId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = securityEvaluator.resolveAndRequireTenant(principal);
        byte[] bytes = locationId != null
                ? exportService.exportRegisterEodPdf(tenantId, startDate, endDate, locationId, principal)
                : exportService.exportRegisterEodPdf(tenantId, startDate, endDate, principal);
        return buildResponse(bytes, "register_eod_" + getTodayDateString() + ".pdf", PDF_CONTENT_TYPE);
    }

    // =========================================================================
    // 6. GST STATUTORY EXPORTS (OWNER & SUPER_ADMIN ONLY)
    // =========================================================================

    @GetMapping("/gst/excel")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<byte[]> exportGstExcel(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant endDate,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = securityEvaluator.resolveAndRequireTenant(principal);
        byte[] bytes = exportService.exportGstExcel(tenantId, startDate, endDate, principal);
        return buildResponse(bytes, "gst_statutory_summary_" + getTodayDateString() + ".xlsx", EXCEL_CONTENT_TYPE);
    }

    @GetMapping("/gst/pdf")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<byte[]> exportGstPdf(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant endDate,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = securityEvaluator.resolveAndRequireTenant(principal);
        byte[] bytes = exportService.exportGstPdf(tenantId, startDate, endDate, principal);
        return buildResponse(bytes, "gst_statutory_summary_" + getTodayDateString() + ".pdf", PDF_CONTENT_TYPE);
    }

    // =========================================================================
    // 7. CUSTOMERS DOMAIN EXPORTS
    // =========================================================================

    @GetMapping("/customers/excel")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<byte[]> exportCustomersExcel(@AuthenticationPrincipal UserPrincipal principal) {
        String tenantId = securityEvaluator.resolveAndRequireTenant(principal);
        byte[] bytes = exportService.exportCategoryExcel(tenantId, "CUSTOMERS", principal);
        return buildResponse(bytes, "report_customers_" + getTodayDateString() + ".xlsx", EXCEL_CONTENT_TYPE);
    }

    @GetMapping("/customers/pdf")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<byte[]> exportCustomersPdf(@AuthenticationPrincipal UserPrincipal principal) {
        String tenantId = securityEvaluator.resolveAndRequireTenant(principal);
        byte[] bytes = exportService.exportCategoryPdf(tenantId, "CUSTOMERS", principal);
        return buildResponse(bytes, "report_customers_" + getTodayDateString() + ".pdf", PDF_CONTENT_TYPE);
    }

    // =========================================================================
    // 8. BACKWARD-COMPATIBLE CATEGORY EXPORTS (12 CATEGORIES)
    // =========================================================================

    @GetMapping("/category/{category}/excel")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<byte[]> exportCategoryExcel(
            @PathVariable String category,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = securityEvaluator.resolveAndRequireTenant(principal);
        byte[] bytes = exportService.exportCategoryExcel(tenantId, category, principal);
        return buildResponse(bytes, "report_" + category.toLowerCase() + "_" + getTodayDateString() + ".xlsx", EXCEL_CONTENT_TYPE);
    }

    @GetMapping("/category/{category}/pdf")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<byte[]> exportCategoryPdf(
            @PathVariable String category,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = securityEvaluator.resolveAndRequireTenant(principal);
        byte[] bytes = exportService.exportCategoryPdf(tenantId, category, principal);
        return buildResponse(bytes, "report_" + category.toLowerCase() + "_" + getTodayDateString() + ".pdf", PDF_CONTENT_TYPE);
    }

    // =========================================================================
    // 9. STAFF PERFORMANCE, CONTRIBUTION & PLATFORM CONSOLIDATION EXPORTS (Phase 5.8)
    // =========================================================================

    @GetMapping("/staff-performance/excel")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<byte[]> exportStaffPerformanceExcel(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant endDate,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = securityEvaluator.resolveAndRequireTenant(principal);
        byte[] bytes = exportService.exportStaffPerformanceExcel(tenantId, startDate, endDate, principal);
        return buildResponse(bytes, "staff_performance_" + getTodayDateString() + ".xlsx", EXCEL_CONTENT_TYPE);
    }

    @GetMapping("/staff-performance/pdf")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<byte[]> exportStaffPerformancePdf(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant endDate,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = securityEvaluator.resolveAndRequireTenant(principal);
        byte[] bytes = exportService.exportStaffPerformancePdf(tenantId, startDate, endDate, principal);
        return buildResponse(bytes, "staff_performance_" + getTodayDateString() + ".pdf", PDF_CONTENT_TYPE);
    }

    @GetMapping("/contribution/excel")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<byte[]> exportContributionExcel(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant endDate,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = securityEvaluator.resolveAndRequireTenant(principal);
        byte[] bytes = exportService.exportContributionExcel(tenantId, startDate, endDate, principal);
        return buildResponse(bytes, "brand_category_contribution_" + getTodayDateString() + ".xlsx", EXCEL_CONTENT_TYPE);
    }

    @GetMapping("/contribution/pdf")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<byte[]> exportContributionPdf(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant endDate,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = securityEvaluator.resolveAndRequireTenant(principal);
        byte[] bytes = exportService.exportContributionPdf(tenantId, startDate, endDate, principal);
        return buildResponse(bytes, "brand_category_contribution_" + getTodayDateString() + ".pdf", PDF_CONTENT_TYPE);
    }

    @GetMapping("/platform-consolidation/excel")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<byte[]> exportPlatformConsolidationExcel(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant endDate,
            @RequestParam(required = false) List<String> tenantIds,
            @RequestParam(defaultValue = "netBilling") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDirection,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        byte[] bytes = exportService.exportPlatformConsolidationExcel(startDate, endDate, tenantIds, sortBy, sortDirection, principal);
        return buildResponse(bytes, "platform_consolidation_" + getTodayDateString() + ".xlsx", EXCEL_CONTENT_TYPE);
    }

    @GetMapping("/platform-consolidation/pdf")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<byte[]> exportPlatformConsolidationPdf(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant endDate,
            @RequestParam(required = false) List<String> tenantIds,
            @RequestParam(defaultValue = "netBilling") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDirection,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        byte[] bytes = exportService.exportPlatformConsolidationPdf(startDate, endDate, tenantIds, sortBy, sortDirection, principal);
        return buildResponse(bytes, "platform_consolidation_" + getTodayDateString() + ".pdf", PDF_CONTENT_TYPE);
    }

    // =========================================================================
    // 10. LOCATION CONSOLIDATION & SALES COMPARISON EXPORTS (Phase 5.9)
    // =========================================================================

    @GetMapping("/locations-consolidation/excel")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<byte[]> exportLocationConsolidationExcel(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant endDate,
            @RequestParam(required = false) Long locationId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = securityEvaluator.resolveAndRequireTenant(principal);
        byte[] bytes = exportService.exportLocationConsolidationExcel(tenantId, startDate, endDate, locationId, principal);
        return buildResponse(bytes, "location_consolidation_" + getTodayDateString() + ".xlsx", EXCEL_CONTENT_TYPE);
    }

    @GetMapping("/locations-consolidation/pdf")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<byte[]> exportLocationConsolidationPdf(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant endDate,
            @RequestParam(required = false) Long locationId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = securityEvaluator.resolveAndRequireTenant(principal);
        byte[] bytes = exportService.exportLocationConsolidationPdf(tenantId, startDate, endDate, locationId, principal);
        return buildResponse(bytes, "location_consolidation_" + getTodayDateString() + ".pdf", PDF_CONTENT_TYPE);
    }

    @GetMapping("/sales-comparison/excel")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<byte[]> exportSalesComparisonExcel(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant endDate,
            @RequestParam(defaultValue = "PREVIOUS_PERIOD") String comparisonMode,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = securityEvaluator.resolveAndRequireTenant(principal);
        byte[] bytes = exportService.exportSalesComparisonExcel(tenantId, startDate, endDate, comparisonMode, principal);
        return buildResponse(bytes, "sales_comparison_" + getTodayDateString() + ".xlsx", EXCEL_CONTENT_TYPE);
    }

    @GetMapping("/sales-comparison/pdf")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<byte[]> exportSalesComparisonPdf(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant endDate,
            @RequestParam(defaultValue = "PREVIOUS_PERIOD") String comparisonMode,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = securityEvaluator.resolveAndRequireTenant(principal);
        byte[] bytes = exportService.exportSalesComparisonPdf(tenantId, startDate, endDate, comparisonMode, principal);
        return buildResponse(bytes, "sales_comparison_" + getTodayDateString() + ".pdf", PDF_CONTENT_TYPE);
    }

    // =========================================================================
    // 11. STOCK TRANSFERS EXPORTS (Phase 5.10)
    // =========================================================================

    @GetMapping("/stock-transfers/excel")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<byte[]> exportStockTransfersExcel(
            @RequestParam(required = false) Long locationId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = securityEvaluator.resolveAndRequireTenant(principal);
        byte[] bytes = exportService.exportStockTransfersExcel(tenantId, locationId, principal);
        return buildResponse(bytes, "stock_transfers_" + getTodayDateString() + ".xlsx", EXCEL_CONTENT_TYPE);
    }

    @GetMapping("/stock-transfers/pdf")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<byte[]> exportStockTransfersPdf(
            @RequestParam(required = false) Long locationId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = securityEvaluator.resolveAndRequireTenant(principal);
        byte[] bytes = exportService.exportStockTransfersPdf(tenantId, locationId, principal);
        return buildResponse(bytes, "stock_transfers_" + getTodayDateString() + ".pdf", PDF_CONTENT_TYPE);
    }
}
