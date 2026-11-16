package com.footwear.saas.modules.license.controller;

import com.footwear.saas.common.response.ApiResponse;
import com.footwear.saas.modules.license.dto.LicenseStatusDto;
import com.footwear.saas.modules.license.service.LicenseService;
import com.footwear.saas.multitenancy.TenantContext;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/license")
public class LicenseController {

    private final LicenseService licenseService;

    public LicenseController(LicenseService licenseService) {
        this.licenseService = licenseService;
    }

    private String requireActiveTenant() {
        String tenantId = TenantContext.getTenantId();
        if (tenantId == null || tenantId.isBlank()) {
            throw new AccessDeniedException("Tenant context is required for this operation");
        }
        return tenantId;
    }

    @GetMapping("/me")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<LicenseStatusDto>> getMyLicenseStatus() {
        String tenantId = requireActiveTenant();
        LicenseStatusDto status = licenseService.getLicenseStatus(tenantId);
        return ResponseEntity.ok(ApiResponse.ok(status));
    }
}

