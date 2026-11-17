package com.footwear.saas.modules.license.controller;

import com.footwear.saas.common.response.ApiResponse;
import com.footwear.saas.modules.license.dto.ActivateLicenseKeyRequestDto;
import com.footwear.saas.modules.license.dto.ActivationSuccessResponseDto;
import com.footwear.saas.modules.license.dto.CreateHistoricalExportRequestDto;
import com.footwear.saas.modules.license.dto.HistoricalExportResponseDto;
import com.footwear.saas.modules.license.dto.LicenseNotificationDto;
import com.footwear.saas.modules.license.service.HistoricalDataExportService;
import com.footwear.saas.modules.license.service.LicenseKeyManagementService;
import com.footwear.saas.modules.license.service.LicenseNotificationService;
import com.footwear.saas.multitenancy.TenantContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/license")
public class LicenseKeyController {

    private final LicenseKeyManagementService licenseKeyManagementService;
    private final LicenseNotificationService notificationService;
    private final HistoricalDataExportService exportService;

    public LicenseKeyController(
            LicenseKeyManagementService licenseKeyManagementService,
            LicenseNotificationService notificationService,
            HistoricalDataExportService exportService
    ) {
        this.licenseKeyManagementService = licenseKeyManagementService;
        this.notificationService = notificationService;
        this.exportService = exportService;
    }

    private String requireTenant() {
        String tenantId = TenantContext.getTenantId();
        if (tenantId == null || tenantId.isBlank()) {
            throw new AccessDeniedException("Tenant context is required for this operation");
        }
        return tenantId;
    }

    @PostMapping("/activate")
    @PreAuthorize("hasRole('SHOP_OWNER')")
    public ResponseEntity<ApiResponse<ActivationSuccessResponseDto>> activateLicense(
            @Valid @RequestBody ActivateLicenseKeyRequestDto dto,
            HttpServletRequest request,
            Authentication authentication
    ) {
        String tenantId = requireTenant();
        String clientIp = resolveClientIp(request);
        String username = authentication != null ? authentication.getName() : "SHOP_OWNER";

        ActivationSuccessResponseDto result = licenseKeyManagementService.activateLicenseKey(
                tenantId, dto, clientIp, username
        );
        return ResponseEntity.ok(ApiResponse.ok(result));
    }

    @GetMapping("/notifications")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF')")
    public ResponseEntity<ApiResponse<List<LicenseNotificationDto>>> getMyNotifications() {
        String tenantId = requireTenant();
        List<LicenseNotificationDto> list = notificationService.getNotificationsForTenant(tenantId);
        return ResponseEntity.ok(ApiResponse.ok(list));
    }

    @PutMapping("/notifications/{id}/read")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF')")
    public ResponseEntity<ApiResponse<String>> markNotificationRead(@PathVariable Long id) {
        String tenantId = requireTenant();
        notificationService.markAsRead(id, tenantId);
        return ResponseEntity.ok(ApiResponse.ok("Notification marked as read"));
    }

    @PostMapping("/export")
    @PreAuthorize("hasRole('SHOP_OWNER')")
    public ResponseEntity<ApiResponse<HistoricalExportResponseDto>> createHistoricalExport(
            @Valid @RequestBody CreateHistoricalExportRequestDto dto,
            HttpServletRequest request,
            Authentication authentication
    ) {
        String tenantId = requireTenant();
        String username = authentication != null ? authentication.getName() : "SHOP_OWNER";
        String clientIp = resolveClientIp(request);

        HistoricalExportResponseDto res = exportService.createExport(tenantId, dto, username, clientIp);
        return ResponseEntity.ok(ApiResponse.ok(res));
    }

    @GetMapping("/export/{downloadToken}")
    @PreAuthorize("hasRole('SHOP_OWNER')")
    public ResponseEntity<byte[]> downloadExport(@PathVariable String downloadToken) {
        String tenantId = requireTenant();
        byte[] bytes = exportService.downloadExport(downloadToken, tenantId);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"export_" + downloadToken + ".bin\"")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(bytes);
    }

    private String resolveClientIp(HttpServletRequest request) {
        String xf = request.getHeader("X-Forwarded-For");
        if (xf != null && !xf.isBlank()) {
            return xf.split(",")[0].trim();
        }
        return request.getRemoteAddr() != null ? request.getRemoteAddr() : "127.0.0.1";
    }
}

