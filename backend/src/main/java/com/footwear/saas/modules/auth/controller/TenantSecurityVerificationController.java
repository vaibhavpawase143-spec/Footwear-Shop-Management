package com.footwear.saas.modules.auth.controller;

import com.footwear.saas.common.response.ApiResponse;
import com.footwear.saas.multitenancy.TenantContext;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/test")
public class TenantSecurityVerificationController {

    @GetMapping("/super-admin")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<String>> superAdminEndpoint() {
        return ResponseEntity.ok(ApiResponse.ok("Access granted: SUPER_ADMIN authorized", "PLATFORM_ACCESS"));
    }

    @GetMapping("/shop-owner")
    @PreAuthorize("hasRole('SHOP_OWNER')")
    public ResponseEntity<ApiResponse<String>> shopOwnerEndpoint() {
        return ResponseEntity.ok(ApiResponse.ok("Access granted: SHOP_OWNER authorized", "OWNER_ACCESS"));
    }

    @GetMapping("/staff")
    @PreAuthorize("hasAnyRole('STAFF', 'SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<String>> staffEndpoint() {
        return ResponseEntity.ok(ApiResponse.ok("Access granted: STAFF/OWNER authorized", "STAFF_ACCESS"));
    }

    @GetMapping("/tenant-data")
    public ResponseEntity<ApiResponse<Map<String, String>>> tenantDataEndpoint() {
        String activeTenant = TenantContext.getTenantId();
        return ResponseEntity.ok(ApiResponse.ok("Tenant data retrieved", Map.of(
                "activeTenantId", activeTenant != null ? activeTenant : "NONE"
        )));
    }
}
