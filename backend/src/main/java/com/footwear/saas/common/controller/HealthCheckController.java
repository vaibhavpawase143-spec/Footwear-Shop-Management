package com.footwear.saas.common.controller;

import com.footwear.saas.common.response.ApiResponse;
import com.footwear.saas.multitenancy.TenantContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/health")
public class HealthCheckController {

    @Value("${spring.profiles.active:dev}")
    private String activeProfile;

    @GetMapping
    public ResponseEntity<ApiResponse<Map<String, Object>>> getHealthStatus() {
        String currentTenant = TenantContext.getTenantId();
        Map<String, Object> statusData = Map.of(
                "status", "UP",
                "service", "footwear-shop-management",
                "profile", activeProfile,
                "tenantResolved", currentTenant != null,
                "currentTenant", currentTenant != null ? currentTenant : "none"
        );
        return ResponseEntity.ok(ApiResponse.ok("System is operational", statusData));
    }
}

