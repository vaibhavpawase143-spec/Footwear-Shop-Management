package com.footwear.saas.modules.license.controller;

import com.footwear.saas.common.response.ApiResponse;
import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.license.dto.CreatePaymentRequestDto;
import com.footwear.saas.modules.license.dto.PaymentRequestDto;
import com.footwear.saas.modules.license.dto.PublicPaymentInstructionsDto;
import com.footwear.saas.modules.license.service.LicensePaymentService;
import com.footwear.saas.multitenancy.TenantContext;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.util.List;

@RestController
@RequestMapping("/api/v1/license/payments")
public class LicensePaymentController {

    private final LicensePaymentService licensePaymentService;

    public LicensePaymentController(LicensePaymentService licensePaymentService) {
        this.licensePaymentService = licensePaymentService;
    }

    private String requireTenantContext() {
        String tenantId = TenantContext.getTenantId();
        if (tenantId == null || tenantId.isBlank()) {
            throw new AccessDeniedException("Active tenant context is required for this operation");
        }
        return tenantId;
    }

    @GetMapping("/instructions")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<PublicPaymentInstructionsDto>> getPaymentInstructions() {
        String tenantId = TenantContext.getTenantId();
        PublicPaymentInstructionsDto instructions = licensePaymentService.getPublicPaymentInstructions(tenantId);
        return ResponseEntity.ok(ApiResponse.ok(instructions));
    }

    @PostMapping(value = "/requests", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('SHOP_OWNER')")
    public ResponseEntity<ApiResponse<PaymentRequestDto>> submitPaymentRequestMultipart(
            @Valid @ModelAttribute CreatePaymentRequestDto request,
            @RequestParam(value = "screenshot", required = false) MultipartFile screenshot,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = requireTenantContext();
        PaymentRequestDto response = licensePaymentService.submitPaymentRequest(
                tenantId, request, screenshot, principal.getUsername()
        );
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Payment request submitted successfully and is pending Super Admin verification", response));
    }

    @PostMapping(value = "/requests", consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasRole('SHOP_OWNER')")
    public ResponseEntity<ApiResponse<PaymentRequestDto>> submitPaymentRequestJson(
            @Valid @RequestBody CreatePaymentRequestDto request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = requireTenantContext();
        PaymentRequestDto response = licensePaymentService.submitPaymentRequest(
                tenantId, request, null, principal.getUsername()
        );
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Payment request submitted successfully and is pending Super Admin verification", response));
    }

    @GetMapping("/requests")
    @PreAuthorize("hasRole('SHOP_OWNER')")
    public ResponseEntity<ApiResponse<List<PaymentRequestDto>>> getMyPaymentRequests() {
        String tenantId = requireTenantContext();
        List<PaymentRequestDto> requests = licensePaymentService.getMyPaymentRequests(tenantId);
        return ResponseEntity.ok(ApiResponse.ok(requests));
    }

    @GetMapping("/requests/{id}/screenshot")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")
    public ResponseEntity<Resource> getPaymentScreenshot(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal
    ) throws IOException {
        String callerTenantId = principal.getTenantId();
        boolean isSuperAdmin = principal.isSuperAdmin();

        Resource resource = licensePaymentService.getPaymentScreenshot(id, callerTenantId, isSuperAdmin);
        String contentType = Files.probeContentType(resource.getFile().toPath());
        if (contentType == null) {
            contentType = MediaType.APPLICATION_OCTET_STREAM_VALUE;
        }

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + resource.getFilename() + "\"")
                .body(resource);
    }
}
