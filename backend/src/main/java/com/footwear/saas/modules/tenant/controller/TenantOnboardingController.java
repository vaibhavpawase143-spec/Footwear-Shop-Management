package com.footwear.saas.modules.tenant.controller;

import com.footwear.saas.common.response.ApiResponse;
import com.footwear.saas.modules.auth.dto.AuthResponse;
import com.footwear.saas.modules.tenant.dto.AcceptInvitationRequest;
import com.footwear.saas.modules.tenant.dto.TenantOnboardingRequest;
import com.footwear.saas.modules.tenant.service.StaffManagementService;
import com.footwear.saas.modules.tenant.service.TenantManagementService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class TenantOnboardingController {

    private final TenantManagementService tenantManagementService;
    private final StaffManagementService staffManagementService;

    public TenantOnboardingController(
            TenantManagementService tenantManagementService,
            StaffManagementService staffManagementService
    ) {
        this.tenantManagementService = tenantManagementService;
        this.staffManagementService = staffManagementService;
    }

    /**
     * Public endpoint for footwear retailers to register a new shop and initial shop owner account.
     */
    @PostMapping("/tenants/onboard")
    public ResponseEntity<ApiResponse<AuthResponse>> onboardTenant(
            @Valid @RequestBody TenantOnboardingRequest request,
            HttpServletRequest httpRequest
    ) {
        AuthResponse response = tenantManagementService.onboardTenant(request, httpRequest);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Footwear shop registered and provisioned successfully", response));
    }

    /**
     * Public endpoint for invited staff members to accept invitations and complete onboarding.
     */
    @PostMapping("/auth/invitation/accept")
    public ResponseEntity<ApiResponse<AuthResponse>> acceptStaffInvitation(
            @Valid @RequestBody AcceptInvitationRequest request,
            HttpServletRequest httpRequest
    ) {
        AuthResponse response = staffManagementService.acceptInvitation(request, httpRequest);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Staff invitation accepted and account created", response));
    }
}

