package com.footwear.saas.modules.backup.controller;

import com.footwear.saas.common.response.ApiResponse;
import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.backup.dto.*;
import com.footwear.saas.modules.backup.entity.BackupPaymentRequest;
import com.footwear.saas.modules.backup.entity.BackupPricingPlan;
import com.footwear.saas.modules.backup.entity.BackupRestoreLog;
import com.footwear.saas.modules.backup.service.BackupEntitlementService;
import com.footwear.saas.modules.backup.service.BackupExecutionService;
import com.footwear.saas.modules.backup.service.BackupPricingService;
import com.footwear.saas.modules.backup.service.BackupRestoreService;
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
@RequestMapping("/api/v1/backup")
public class BackupController {

    private final BackupEntitlementService entitlementService;
    private final BackupExecutionService executionService;
    private final BackupRestoreService restoreService;
    private final BackupPricingService pricingService;

    public BackupController(
            BackupEntitlementService entitlementService,
            BackupExecutionService executionService,
            BackupRestoreService restoreService,
            BackupPricingService pricingService
    ) {
        this.entitlementService = entitlementService;
        this.executionService = executionService;
        this.restoreService = restoreService;
        this.pricingService = pricingService;
    }

    private String requireTenant() {
        String tenantId = TenantContext.getTenantId();
        if (tenantId == null || tenantId.isBlank()) {
            throw new AccessDeniedException("Tenant context is required");
        }
        return tenantId;
    }

    @GetMapping("/entitlement")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<BackupEntitlementDto>> getEntitlement() {
        String tenantId = requireTenant();
        BackupEntitlementDto entitlement = entitlementService.getEntitlement(tenantId);
        return ResponseEntity.ok(ApiResponse.ok(entitlement));
    }

    @GetMapping("/plans")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<BackupPricingPlan>>> getActivePlans() {
        List<BackupPricingPlan> plans = pricingService.getActivePlans();
        return ResponseEntity.ok(ApiResponse.ok(plans));
    }

    @PostMapping("/payments/submit")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<BackupPaymentRequest>> submitPayment(
            @Valid @RequestBody BackupPaymentSubmitDto dto
    ) {
        String tenantId = requireTenant();
        BackupPaymentRequest req = pricingService.submitPaymentRequest(tenantId, dto);
        return ResponseEntity.ok(ApiResponse.ok("Payment request submitted successfully", req));
    }

    @GetMapping("/payments")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<BackupPaymentRequest>>> getMyPaymentRequests() {
        String tenantId = requireTenant();
        List<BackupPaymentRequest> list = pricingService.getTenantPaymentRequests(tenantId);
        return ResponseEntity.ok(ApiResponse.ok(list));
    }

    @PostMapping("/create")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<BackupRecordDto>> createBackup(
            @RequestBody(required = false) CreateBackupRequestDto request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = requireTenant();
        if (principal.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_STAFF"))) {
            boolean allowed = entitlementService.checkStaffBackupPermission(tenantId, principal.getId(), "BACKUP");
            if (!allowed) {
                throw new AccessDeniedException("Staff does not have permission to trigger manual backups");
            }
        }

        BackupRecordDto record = executionService.createBackup(tenantId, principal.getUsername(), request, null);
        return ResponseEntity.ok(ApiResponse.ok("Backup completed successfully", record));
    }

    @GetMapping("/list")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<BackupRecordDto>>> getBackups(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = requireTenant();
        if (principal.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_STAFF"))) {
            boolean allowed = entitlementService.checkStaffBackupPermission(tenantId, principal.getId(), "HISTORY");
            if (!allowed) {
                throw new AccessDeniedException("Staff does not have permission to view backup history");
            }
        }
        List<BackupRecordDto> list = executionService.getBackups(tenantId);
        return ResponseEntity.ok(ApiResponse.ok(list));
    }

    @GetMapping("/download")
    public ResponseEntity<byte[]> downloadBackup(@RequestParam("token") String token) {
        byte[] bytes = executionService.downloadBackupByToken(token, false);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"backup_export.enc\"")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(bytes);
    }

    @PostMapping("/restore")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<BackupRestoreLog>> restoreBackup(
            @Valid @RequestBody BackupRestoreRequestDto request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = requireTenant();
        if (principal.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_STAFF"))) {
            boolean allowed = entitlementService.checkStaffBackupPermission(tenantId, principal.getId(), "RESTORE");
            if (!allowed) {
                throw new AccessDeniedException("Staff does not have permission to perform restore operations");
            }
        }
        BackupRestoreLog log = restoreService.executeRestore(tenantId, principal.getUsername(), request);
        return ResponseEntity.ok(ApiResponse.ok("Restore operation completed", log));
    }

    @GetMapping("/restore/logs")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<BackupRestoreLog>>> getRestoreLogs() {
        String tenantId = requireTenant();
        List<BackupRestoreLog> logs = restoreService.getRestoreLogs(tenantId);
        return ResponseEntity.ok(ApiResponse.ok(logs));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Void>> deleteBackup(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = requireTenant();
        if (principal.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_STAFF"))) {
            boolean allowed = entitlementService.checkStaffBackupPermission(tenantId, principal.getId(), "DELETE");
            if (!allowed) {
                throw new AccessDeniedException("Staff does not have permission to delete backups");
            }
        }
        executionService.deleteBackup(tenantId, id);
        return ResponseEntity.ok(ApiResponse.ok("Backup deleted successfully", null));
    }

    @GetMapping("/staff-permissions")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<StaffBackupPermissionDto>>> getStaffPermissions() {
        String tenantId = requireTenant();
        return ResponseEntity.ok(ApiResponse.ok(pricingService.getStaffPermissions(tenantId)));
    }

    @PostMapping("/staff-permissions")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Void>> saveStaffPermission(@RequestBody StaffBackupPermissionDto dto) {
        String tenantId = requireTenant();
        pricingService.saveStaffPermission(tenantId, dto);
        return ResponseEntity.ok(ApiResponse.ok("Permission updated successfully", null));
    }
}
