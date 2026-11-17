package com.footwear.saas.modules.gst.controller;

import com.footwear.saas.common.response.ApiResponse;
import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.gst.dto.GstReportSummaryDto;
import com.footwear.saas.modules.gst.dto.Gstr1ReturnDto;
import com.footwear.saas.modules.gst.dto.Gstr2bReconciliationDto;
import com.footwear.saas.modules.gst.dto.Gstr3bReturnDto;
import com.footwear.saas.modules.gst.dto.HsnSummaryDto;
import com.footwear.saas.modules.gst.service.GstReportService;
import com.footwear.saas.multitenancy.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

@RestController
@RequestMapping("/api/v1/gst/reports")
@RequiredArgsConstructor
public class GstReportController {

    private final GstReportService reportService;

    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<GstReportSummaryDto>> getSummary(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = resolveTenantId(principal);
        GstReportSummaryDto summary = reportService.generateSummaryReport(
                tenantId,
                startDate != null ? startDate.atStartOfDay().toInstant(ZoneOffset.UTC) : null,
                endDate != null ? endDate.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC) : null
        );
        return ResponseEntity.ok(ApiResponse.ok("GST Summary report generated", summary));
    }

    @GetMapping("/hsn")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<HsnSummaryDto>>> getHsnSummary(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = resolveTenantId(principal);
        List<HsnSummaryDto> list = reportService.generateHsnSummary(
                tenantId,
                startDate != null ? startDate.atStartOfDay().toInstant(ZoneOffset.UTC) : null,
                endDate != null ? endDate.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC) : null
        );
        return ResponseEntity.ok(ApiResponse.ok("HSN summary report generated", list));
    }

    @GetMapping("/gstr1")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Gstr1ReturnDto>> getGstr1(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = resolveTenantId(principal);
        Gstr1ReturnDto dto = reportService.generateGstr1(
                tenantId,
                startDate != null ? startDate.atStartOfDay().toInstant(ZoneOffset.UTC) : null,
                endDate != null ? endDate.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC) : null
        );
        return ResponseEntity.ok(ApiResponse.ok("GSTR-1 report generated", dto));
    }

    @GetMapping(value = "/gstr1/export-json", produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<String> exportGstr1Json(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = resolveTenantId(principal);
        String json = reportService.exportGstr1Json(
                tenantId,
                startDate != null ? startDate.atStartOfDay().toInstant(ZoneOffset.UTC) : null,
                endDate != null ? endDate.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC) : null
        );
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"GSTR1_" + (startDate != null ? startDate : "ALL") + ".json\"")
                .body(json);
    }

    @GetMapping("/gstr3b")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Gstr3bReturnDto>> getGstr3b(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = resolveTenantId(principal);
        Gstr3bReturnDto dto = reportService.generateGstr3b(
                tenantId,
                startDate != null ? startDate.atStartOfDay().toInstant(ZoneOffset.UTC) : null,
                endDate != null ? endDate.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC) : null
        );
        return ResponseEntity.ok(ApiResponse.ok("GSTR-3B report generated", dto));
    }

    @GetMapping(value = "/gstr3b/export-json", produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<String> exportGstr3bJson(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = resolveTenantId(principal);
        String json = reportService.exportGstr3bJson(
                tenantId,
                startDate != null ? startDate.atStartOfDay().toInstant(ZoneOffset.UTC) : null,
                endDate != null ? endDate.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC) : null
        );
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"GSTR3B_" + (startDate != null ? startDate : "ALL") + ".json\"")
                .body(json);
    }

    @GetMapping("/gstr2b-reconciliation")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Gstr2bReconciliationDto>> getGstr2bReconciliation(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = resolveTenantId(principal);
        Gstr2bReconciliationDto dto = reportService.generateGstr2bReconciliation(tenantId, startDate, endDate);
        return ResponseEntity.ok(ApiResponse.ok("GSTR-2B reconciliation report generated", dto));
    }

    @GetMapping(value = "/sales/export-csv", produces = "text/csv")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<String> exportSalesCsv(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = resolveTenantId(principal);
        String csv = reportService.exportSalesCsv(
                tenantId,
                startDate != null ? startDate.atStartOfDay().toInstant(ZoneOffset.UTC) : null,
                endDate != null ? endDate.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC) : null
        );
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"GST_Sales_" + (startDate != null ? startDate : "ALL") + ".csv\"")
                .body(csv);
    }

    private String resolveTenantId(UserPrincipal principal) {
        if (principal != null && principal.getTenantId() != null) {
            return principal.getTenantId();
        }
        String ctx = TenantContext.getTenantId();
        if (ctx != null && !ctx.isBlank()) {
            return ctx;
        }
        throw new IllegalStateException("Tenant ID not found in security context");
    }
}
