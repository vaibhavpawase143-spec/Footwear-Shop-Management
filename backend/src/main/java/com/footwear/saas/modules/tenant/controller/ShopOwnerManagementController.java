package com.footwear.saas.modules.tenant.controller;

import com.footwear.saas.common.response.ApiResponse;
import com.footwear.saas.modules.auth.dto.UserSummaryDto;
import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.tenant.dto.*;
import com.footwear.saas.modules.tenant.service.StaffManagementService;
import com.footwear.saas.modules.tenant.service.TenantManagementService;
import com.footwear.saas.multitenancy.TenantContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/tenant")
@PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
public class ShopOwnerManagementController {

    private final TenantManagementService tenantManagementService;
    private final StaffManagementService staffManagementService;

    public ShopOwnerManagementController(
            TenantManagementService tenantManagementService,
            StaffManagementService staffManagementService
    ) {
        this.tenantManagementService = tenantManagementService;
        this.staffManagementService = staffManagementService;
    }

    private String requireActiveTenant() {
        String tenantId = TenantContext.getTenantId();
        if (tenantId == null || tenantId.isBlank()) {
            throw new AccessDeniedException("Tenant context is required for this operation");
        }
        return tenantId;
    }

    @GetMapping("/profile")
    public ResponseEntity<ApiResponse<TenantProfileResponse>> getProfile() {
        String tenantId = requireActiveTenant();
        TenantProfileResponse profile = tenantManagementService.getTenantProfile(tenantId);
        return ResponseEntity.ok(ApiResponse.ok(profile));
    }

    @PutMapping("/profile")
    public ResponseEntity<ApiResponse<TenantProfileResponse>> updateProfile(
            @Valid @RequestBody UpdateShopProfileRequest request,
            HttpServletRequest httpRequest
    ) {
        String tenantId = requireActiveTenant();
        TenantProfileResponse profile = tenantManagementService.updateTenantProfile(tenantId, request, httpRequest);
        return ResponseEntity.ok(ApiResponse.ok("Shop profile updated successfully", profile));
    }

    @GetMapping("/settings")
    public ResponseEntity<ApiResponse<TenantSettingsDto>> getSettings() {
        String tenantId = requireActiveTenant();
        TenantSettingsDto settings = tenantManagementService.getTenantSettings(tenantId);
        return ResponseEntity.ok(ApiResponse.ok(settings));
    }

    @PutMapping("/settings")
    public ResponseEntity<ApiResponse<TenantSettingsDto>> updateSettings(
            @RequestBody TenantSettingsDto request,
            HttpServletRequest httpRequest
    ) {
        String tenantId = requireActiveTenant();
        TenantSettingsDto settings = tenantManagementService.updateTenantSettings(tenantId, request, httpRequest);
        return ResponseEntity.ok(ApiResponse.ok("Shop settings updated successfully", settings));
    }

    @GetMapping("/staff")
    public ResponseEntity<ApiResponse<List<UserSummaryDto>>> getStaffList() {
        String tenantId = requireActiveTenant();
        List<UserSummaryDto> staffList = staffManagementService.listStaff(tenantId);
        return ResponseEntity.ok(ApiResponse.ok(staffList));
    }

    @PostMapping("/staff/invite")
    public ResponseEntity<ApiResponse<StaffInvitationResponse>> inviteStaff(
            @Valid @RequestBody InviteStaffRequest request,
            @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest httpRequest
    ) {
        String tenantId = requireActiveTenant();
        StaffInvitationResponse invitation = staffManagementService.inviteStaff(
                tenantId,
                principal.getId(),
                request,
                httpRequest
        );
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Staff invitation issued successfully", invitation));
    }

    @GetMapping("/staff/invitations")
    public ResponseEntity<ApiResponse<List<StaffInvitationResponse>>> getInvitations() {
        String tenantId = requireActiveTenant();
        List<StaffInvitationResponse> invitations = staffManagementService.listInvitations(tenantId);
        return ResponseEntity.ok(ApiResponse.ok(invitations));
    }

    @DeleteMapping("/staff/invitations/{invitationId}")
    public ResponseEntity<ApiResponse<Void>> revokeInvitation(
            @PathVariable Long invitationId,
            HttpServletRequest httpRequest
    ) {
        String tenantId = requireActiveTenant();
        staffManagementService.revokeInvitation(tenantId, invitationId, httpRequest);
        return ResponseEntity.ok(ApiResponse.ok("Staff invitation revoked", null));
    }

    @GetMapping("/staff/{userId}")
    public ResponseEntity<ApiResponse<UserSummaryDto>> getStaffById(@PathVariable Long userId) {
        String tenantId = requireActiveTenant();
        UserSummaryDto staff = staffManagementService.getStaffById(tenantId, userId);
        return ResponseEntity.ok(ApiResponse.ok("Staff retrieved successfully", staff));
    }

    @PatchMapping("/staff/{userId}/status")
    public ResponseEntity<ApiResponse<UserSummaryDto>> toggleStaffStatus(
            @PathVariable Long userId,
            @RequestBody Map<String, Boolean> body,
            @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest httpRequest
    ) {
        String tenantId = requireActiveTenant();
        boolean active = body.getOrDefault("active", true);
        UserSummaryDto updated = staffManagementService.toggleStaffStatus(
                tenantId,
                principal.getId(),
                userId,
                active,
                httpRequest
        );
        return ResponseEntity.ok(ApiResponse.ok("Staff status updated successfully", updated));
    }

    @PutMapping("/staff/{userId}/role")
    public ResponseEntity<ApiResponse<UserSummaryDto>> assignStaffRole(
            @PathVariable Long userId,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest httpRequest
    ) {
        String tenantId = requireActiveTenant();
        String roleName = body.get("roleName");
        UserSummaryDto updated = staffManagementService.assignStaffRole(
                tenantId,
                principal.getId(),
                userId,
                roleName,
                httpRequest
        );
        return ResponseEntity.ok(ApiResponse.ok("Staff role updated successfully", updated));
    }
}

