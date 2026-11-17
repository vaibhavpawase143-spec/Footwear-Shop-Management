package com.footwear.saas.modules.reports.controller;

import com.footwear.saas.common.response.ApiResponse;
import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.reports.dto.*;
import com.footwear.saas.modules.reports.entity.SavedReport;
import com.footwear.saas.modules.reports.entity.ScheduledReport;
import com.footwear.saas.modules.reports.service.BusinessPerformanceScoreService;
import com.footwear.saas.modules.reports.service.CustomReportBuilderService;
import com.footwear.saas.modules.reports.service.ReportsAnalyticsService;
import com.footwear.saas.modules.reports.service.ScheduledReportService;
import com.footwear.saas.multitenancy.TenantContext;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/reports")
public class ReportsController {

    private final ReportsAnalyticsService analyticsService;
    private final BusinessPerformanceScoreService scoreService;
    private final CustomReportBuilderService customReportBuilderService;
    private final ScheduledReportService scheduledReportService;

    public ReportsController(
            ReportsAnalyticsService analyticsService,
            BusinessPerformanceScoreService scoreService,
            CustomReportBuilderService customReportBuilderService,
            ScheduledReportService scheduledReportService
    ) {
        this.analyticsService = analyticsService;
        this.scoreService = scoreService;
        this.customReportBuilderService = customReportBuilderService;
        this.scheduledReportService = scheduledReportService;
    }

    private String requireTenant() {
        String tenantId = TenantContext.getTenantId();
        if (tenantId == null || tenantId.isBlank()) {
            throw new AccessDeniedException("Tenant context is required");
        }
        return tenantId;
    }

    @GetMapping("/score")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<BusinessPerformanceScoreDto>> getPerformanceScore() {
        String tenantId = requireTenant();
        BusinessPerformanceScoreDto score = scoreService.getLatestScore(tenantId);
        return ResponseEntity.ok(ApiResponse.ok(score));
    }

    @GetMapping("/score/history")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<BusinessPerformanceScoreDto>>> getScoreHistory() {
        String tenantId = requireTenant();
        List<BusinessPerformanceScoreDto> history = scoreService.get30DayHistory(tenantId);
        return ResponseEntity.ok(ApiResponse.ok(history));
    }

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

    @PostMapping("/custom/run")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<CustomReportResultDto>> runCustomReport(
            @RequestBody CustomReportQueryDto query,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = requireTenant();
        CustomReportResultDto result = customReportBuilderService.runCustomReport(tenantId, query, principal);
        return ResponseEntity.ok(ApiResponse.ok(result));
    }

    @PostMapping("/custom/export")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<byte[]> exportCustomReport(
            @RequestBody CustomReportQueryDto query,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = requireTenant();
        CustomReportResultDto result = customReportBuilderService.runCustomReport(tenantId, query, principal);
        byte[] excelBytes = customReportBuilderService.exportReportToExcel(result);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"report_export.xlsx\"")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(excelBytes);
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
}
