package com.footwear.saas.modules.maintenance.controller;

import com.footwear.saas.common.response.ApiResponse;
import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.maintenance.dto.HardResetRequestDto;
import com.footwear.saas.modules.maintenance.dto.HardResetResultDto;
import com.footwear.saas.modules.maintenance.dto.SmartCleanupResultDto;
import com.footwear.saas.modules.maintenance.entity.DataCleanupLog;
import com.footwear.saas.modules.maintenance.entity.HardResetLog;
import com.footwear.saas.modules.maintenance.service.DataMaintenanceService;
import com.footwear.saas.multitenancy.TenantContext;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/maintenance")
public class DataMaintenanceController {

    private final DataMaintenanceService maintenanceService;

    public DataMaintenanceController(DataMaintenanceService maintenanceService) {
        this.maintenanceService = maintenanceService;
    }

    private String requireTenant() {
        String tenantId = TenantContext.getTenantId();
        if (tenantId == null || tenantId.isBlank()) {
            throw new AccessDeniedException("Tenant context is required");
        }
        return tenantId;
    }

    @PostMapping("/cleanup")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<SmartCleanupResultDto>> triggerSmartCleanup(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = requireTenant();
        SmartCleanupResultDto result = maintenanceService.executeSmartCleanup(tenantId, principal.getUsername());
        return ResponseEntity.ok(ApiResponse.ok("Smart cleanup executed successfully", result));
    }

    @GetMapping("/cleanup/logs")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<DataCleanupLog>>> getCleanupLogs() {
        String tenantId = requireTenant();
        List<DataCleanupLog> logs = maintenanceService.getCleanupLogs(tenantId);
        return ResponseEntity.ok(ApiResponse.ok(logs));
    }

    @PostMapping("/reset")
    @PreAuthorize("hasRole('SHOP_OWNER')")
    public ResponseEntity<ApiResponse<HardResetResultDto>> triggerHardReset(
            @Valid @RequestBody HardResetRequestDto request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = requireTenant();
        HardResetResultDto result = maintenanceService.executeHardReset(tenantId, principal.getUsername(), request);
        return ResponseEntity.ok(ApiResponse.ok("Hard reset completed successfully", result));
    }

    @GetMapping("/reset/logs")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<HardResetLog>>> getHardResetLogs() {
        String tenantId = requireTenant();
        List<HardResetLog> logs = maintenanceService.getHardResetLogs(tenantId);
        return ResponseEntity.ok(ApiResponse.ok(logs));
    }
}
