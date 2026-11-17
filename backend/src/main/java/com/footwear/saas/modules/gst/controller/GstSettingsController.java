package com.footwear.saas.modules.gst.controller;

import com.footwear.saas.common.response.ApiResponse;
import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.gst.dto.ShopGstSettingDto;
import com.footwear.saas.modules.gst.dto.StaffGstPermissionDto;
import com.footwear.saas.modules.gst.dto.UpdateGstSettingRequestDto;
import com.footwear.saas.modules.gst.service.GstSettingsService;
import com.footwear.saas.multitenancy.TenantContext;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/gst/settings")
@RequiredArgsConstructor
public class GstSettingsController {

    private final GstSettingsService settingsService;

    @GetMapping
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ShopGstSettingDto>> getSettings(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = resolveTenantId(principal);
        ShopGstSettingDto dto = settingsService.getSettings(tenantId);
        return ResponseEntity.ok(ApiResponse.ok("GST settings retrieved successfully", dto));
    }

    @PutMapping
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ShopGstSettingDto>> updateSettings(
            @Valid @RequestBody UpdateGstSettingRequestDto request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = resolveTenantId(principal);
        String performedBy = resolveUsername(principal);
        ShopGstSettingDto updated = settingsService.updateSettings(tenantId, request, performedBy);
        return ResponseEntity.ok(ApiResponse.ok("GST settings updated successfully", updated));
    }

    @GetMapping("/staff/{staffId}/permissions")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<StaffGstPermissionDto>> getStaffPermissions(
            @PathVariable Long staffId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = resolveTenantId(principal);
        StaffGstPermissionDto dto = settingsService.getStaffPermission(tenantId, staffId);
        return ResponseEntity.ok(ApiResponse.ok("Staff GST permissions retrieved", dto));
    }

    @PutMapping("/staff/{staffId}/permissions")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<StaffGstPermissionDto>> updateStaffPermissions(
            @PathVariable Long staffId,
            @RequestBody StaffGstPermissionDto dto,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = resolveTenantId(principal);
        String performedBy = resolveUsername(principal);
        StaffGstPermissionDto updated = settingsService.updateStaffPermission(tenantId, staffId, dto, performedBy);
        return ResponseEntity.ok(ApiResponse.ok("Staff GST permissions updated", updated));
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

    private String resolveUsername(UserPrincipal principal) {
        if (principal != null && principal.getUsername() != null) {
            return principal.getUsername();
        }
        return "SYSTEM";
    }
}
