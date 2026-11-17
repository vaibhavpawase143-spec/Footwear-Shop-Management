package com.footwear.saas.modules.gst.controller;

import com.footwear.saas.common.response.ApiResponse;
import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.gst.dto.CreateCustomRateDto;
import com.footwear.saas.modules.gst.dto.GstCategorySettingDto;
import com.footwear.saas.modules.gst.dto.GstProductSettingDto;
import com.footwear.saas.modules.gst.dto.GstRateDto;
import com.footwear.saas.modules.gst.service.GstRateManagementService;
import com.footwear.saas.multitenancy.TenantContext;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/gst/rates")
@RequiredArgsConstructor
public class GstRateController {

    private final GstRateManagementService rateService;

    @GetMapping
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<GstRateDto>>> getRates(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = resolveTenantId(principal);
        List<GstRateDto> rates = rateService.getAvailableRates(tenantId);
        return ResponseEntity.ok(ApiResponse.ok("GST rates retrieved", rates));
    }

    @PostMapping("/custom")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<GstRateDto>> createCustomRate(
            @Valid @RequestBody CreateCustomRateDto request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = resolveTenantId(principal);
        String performedBy = resolveUsername(principal);
        GstRateDto created = rateService.createCustomRate(tenantId, request, performedBy);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Custom GST rate created", created));
    }

    @GetMapping("/categories")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<GstCategorySettingDto>>> getCategorySettings(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = resolveTenantId(principal);
        List<GstCategorySettingDto> list = rateService.getAllCategorySettings(tenantId);
        return ResponseEntity.ok(ApiResponse.ok("Category GST settings retrieved", list));
    }

    @PutMapping("/categories/{categoryId}")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<GstCategorySettingDto>> updateCategorySetting(
            @PathVariable Long categoryId,
            @RequestParam(required = false, defaultValue = "6403") String hsnCode,
            @RequestParam Long gstRateId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = resolveTenantId(principal);
        String performedBy = resolveUsername(principal);
        GstCategorySettingDto updated = rateService.saveCategorySetting(tenantId, categoryId, hsnCode, gstRateId, performedBy);
        return ResponseEntity.ok(ApiResponse.ok("Category GST setting updated", updated));
    }

    @GetMapping("/products/{productId}")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<GstProductSettingDto>> getProductSetting(
            @PathVariable Long productId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = resolveTenantId(principal);
        return rateService.getProductSetting(tenantId, productId)
                .map(dto -> ResponseEntity.ok(ApiResponse.ok("Product GST override retrieved", dto)))
                .orElseGet(() -> ResponseEntity.ok(ApiResponse.ok("No override set for product", null)));
    }

    @PutMapping("/products/{productId}")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<GstProductSettingDto>> updateProductSetting(
            @PathVariable Long productId,
            @RequestParam(required = false) String hsnCodeOverride,
            @RequestParam(required = false) Long gstRateIdOverride,
            @RequestParam(required = false) String calculationModeOverride,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = resolveTenantId(principal);
        String performedBy = resolveUsername(principal);
        GstProductSettingDto updated = rateService.saveProductSetting(
                tenantId, productId, hsnCodeOverride, gstRateIdOverride, calculationModeOverride, performedBy);
        return ResponseEntity.ok(ApiResponse.ok("Product GST override updated", updated));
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
