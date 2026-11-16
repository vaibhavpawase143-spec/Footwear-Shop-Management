package com.footwear.saas.modules.license.controller;

import com.footwear.saas.common.response.ApiResponse;
import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.license.dto.PaymentRequestDto;
import com.footwear.saas.modules.license.dto.PlatformPaymentConfigDto;
import com.footwear.saas.modules.license.dto.RejectPaymentRequestDto;
import com.footwear.saas.modules.license.dto.VerifyPaymentRequestDto;
import com.footwear.saas.modules.license.entity.PaymentRequestStatus;
import com.footwear.saas.modules.license.service.LicensePaymentService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/admin/license/payments")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class SuperAdminLicensePaymentController {

    private final LicensePaymentService licensePaymentService;

    public SuperAdminLicensePaymentController(LicensePaymentService licensePaymentService) {
        this.licensePaymentService = licensePaymentService;
    }

    @GetMapping("/config")
    public ResponseEntity<ApiResponse<PlatformPaymentConfigDto>> getPlatformPaymentConfig() {
        PlatformPaymentConfigDto config = licensePaymentService.getAdminPlatformPaymentConfig();
        return ResponseEntity.ok(ApiResponse.ok(config));
    }

    @PutMapping("/config")
    public ResponseEntity<ApiResponse<PlatformPaymentConfigDto>> updatePlatformPaymentConfig(
            @Valid @RequestBody PlatformPaymentConfigDto dto,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        PlatformPaymentConfigDto updated = licensePaymentService.updatePlatformPaymentConfig(
                dto, principal.getUsername()
        );
        return ResponseEntity.ok(ApiResponse.ok("Platform payment configuration updated successfully", updated));
    }

    @GetMapping("/requests")
    public ResponseEntity<ApiResponse<Page<PaymentRequestDto>>> listPaymentRequests(
            @RequestParam(required = false) PaymentRequestStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @PageableDefault(size = 20, sort = "submittedAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        Page<PaymentRequestDto> page = licensePaymentService.listAllPaymentRequests(
                status, search, fromDate, toDate, pageable
        );
        return ResponseEntity.ok(ApiResponse.ok(page));
    }

    @PostMapping("/requests/{id}/verify")
    public ResponseEntity<ApiResponse<PaymentRequestDto>> verifyPayment(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) VerifyPaymentRequestDto dto,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        PaymentRequestDto result = licensePaymentService.verifyPayment(
                id, dto != null ? dto : new VerifyPaymentRequestDto(), principal.getUsername()
        );
        return ResponseEntity.ok(ApiResponse.ok("Payment successfully verified and recorded into ledger", result));
    }

    @PostMapping("/requests/{id}/reject")
    public ResponseEntity<ApiResponse<PaymentRequestDto>> rejectPayment(
            @PathVariable Long id,
            @Valid @RequestBody RejectPaymentRequestDto dto,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        PaymentRequestDto result = licensePaymentService.rejectPayment(
                id, dto, principal.getUsername()
        );
        return ResponseEntity.ok(ApiResponse.ok("Payment request rejected", result));
    }
}
