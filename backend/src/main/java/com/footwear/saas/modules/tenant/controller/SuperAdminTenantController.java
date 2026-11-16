package com.footwear.saas.modules.tenant.controller;

import com.footwear.saas.common.response.ApiResponse;
import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.tenant.dto.SuperAdminMetricsResponse;
import com.footwear.saas.modules.tenant.dto.TenantProfileResponse;
import com.footwear.saas.modules.tenant.dto.UpdateTenantStatusRequest;
import com.footwear.saas.modules.tenant.service.TenantManagementService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class SuperAdminTenantController {

    private final TenantManagementService tenantManagementService;

    public SuperAdminTenantController(TenantManagementService tenantManagementService) {
        this.tenantManagementService = tenantManagementService;
    }

    @GetMapping("/tenants")
    public ResponseEntity<ApiResponse<Page<TenantProfileResponse>>> listTenants(
            @RequestParam(required = false) String search,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        Page<TenantProfileResponse> tenants = tenantManagementService.listAllTenants(search, pageable);
        return ResponseEntity.ok(ApiResponse.ok(tenants));
    }

    @GetMapping("/tenants/{tenantId}")
    public ResponseEntity<ApiResponse<TenantProfileResponse>> getTenantDetails(
            @PathVariable String tenantId
    ) {
        TenantProfileResponse tenant = tenantManagementService.getTenantProfile(tenantId);
        return ResponseEntity.ok(ApiResponse.ok(tenant));
    }

    @PatchMapping("/tenants/{tenantId}/status")
    public ResponseEntity<ApiResponse<TenantProfileResponse>> updateTenantStatus(
            @PathVariable String tenantId,
            @Valid @RequestBody UpdateTenantStatusRequest request,
            @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest httpRequest
    ) {
        TenantProfileResponse updated = tenantManagementService.updateTenantStatus(
                tenantId,
                request,
                principal != null ? principal.getUsername() : "SUPER_ADMIN",
                httpRequest
        );
        return ResponseEntity.ok(ApiResponse.ok("Tenant status updated successfully", updated));
    }

    @GetMapping("/metrics")
    public ResponseEntity<ApiResponse<SuperAdminMetricsResponse>> getMetrics() {
        SuperAdminMetricsResponse metrics = tenantManagementService.getPlatformMetrics();
        return ResponseEntity.ok(ApiResponse.ok(metrics));
    }
}

