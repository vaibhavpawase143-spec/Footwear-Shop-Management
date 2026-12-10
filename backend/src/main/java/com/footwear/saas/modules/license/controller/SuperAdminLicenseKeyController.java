package com.footwear.saas.modules.license.controller;

import com.footwear.saas.common.response.ApiResponse;
import com.footwear.saas.modules.license.dto.*;
import com.footwear.saas.modules.license.entity.LicenseKey;
import com.footwear.saas.modules.license.entity.LicenseKeyStatus;
import com.footwear.saas.modules.license.repository.LicenseKeyRepository;
import com.footwear.saas.modules.license.service.LicenseKeyManagementService;
import com.footwear.saas.modules.license.service.LicenseService;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/license")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class SuperAdminLicenseKeyController {

    private final LicenseKeyManagementService licenseKeyManagementService;
    private final LicenseService licenseService;
    private final LicenseKeyRepository licenseKeyRepository;
    private final TenantRepository tenantRepository;

    public SuperAdminLicenseKeyController(
            LicenseKeyManagementService licenseKeyManagementService,
            LicenseService licenseService,
            LicenseKeyRepository licenseKeyRepository,
            TenantRepository tenantRepository
    ) {
        this.licenseKeyManagementService = licenseKeyManagementService;
        this.licenseService = licenseService;
        this.licenseKeyRepository = licenseKeyRepository;
        this.tenantRepository = tenantRepository;
    }

    @GetMapping("/keys/confirm/{paymentRequestId}")
    public ResponseEntity<ApiResponse<LicenseKeyConfirmationDto>> getConfirmationDetails(
            @PathVariable Long paymentRequestId
    ) {
        LicenseKeyConfirmationDto res = licenseKeyManagementService.getConfirmationDetails(paymentRequestId);
        return ResponseEntity.ok(ApiResponse.ok(res));
    }

    @PostMapping("/keys/generate")
    public ResponseEntity<ApiResponse<GeneratedLicenseKeyResponseDto>> generateLicenseKey(
            @Valid @RequestBody GenerateLicenseKeyRequestDto dto,
            Authentication authentication
    ) {
        String adminUsername = authentication != null ? authentication.getName() : "SUPER_ADMIN";
        GeneratedLicenseKeyResponseDto res = licenseKeyManagementService.generateLicenseKey(dto, adminUsername);
        return ResponseEntity.ok(ApiResponse.ok(res));
    }

    @PostMapping("/keys/issue")
    public ResponseEntity<ApiResponse<GeneratedLicenseKeyResponseDto>> issueDirectLicenseKey(
            @Valid @RequestBody DirectIssueLicenseKeyRequestDto dto,
            Authentication authentication
    ) {
        String adminUsername = authentication != null ? authentication.getName() : "SUPER_ADMIN";
        GeneratedLicenseKeyResponseDto res = licenseKeyManagementService.issueDirectLicenseKey(dto, adminUsername);
        return ResponseEntity.ok(ApiResponse.ok(res));
    }

    @PostMapping("/keys/{id}/regenerate")
    public ResponseEntity<ApiResponse<GeneratedLicenseKeyResponseDto>> regenerateLicenseKey(
            @PathVariable Long id,
            @Valid @RequestBody RegenerateLicenseKeyRequestDto dto,
            Authentication authentication
    ) {
        String adminUsername = authentication != null ? authentication.getName() : "SUPER_ADMIN";
        GeneratedLicenseKeyResponseDto res = licenseKeyManagementService.regenerateLicenseKey(id, dto, adminUsername);
        return ResponseEntity.ok(ApiResponse.ok(res));
    }

    @GetMapping("/keys")
    public ResponseEntity<ApiResponse<List<AdminLicenseKeyDetailDto>>> listLicenseKeys(
            @RequestParam(required = false) String tenantId,
            @RequestParam(required = false) String status
    ) {
        List<LicenseKey> keys;
        if (tenantId != null && !tenantId.isBlank()) {
            keys = licenseKeyRepository.findByTenantId(tenantId.trim());
        } else if (status != null && !status.isBlank()) {
            keys = licenseKeyRepository.findByKeyStatus(LicenseKeyStatus.valueOf(status.trim().toUpperCase()));
        } else {
            keys = licenseKeyRepository.findAll();
        }

        List<AdminLicenseKeyDetailDto> dtos = keys.stream().map(k -> {
            Tenant t = tenantRepository.findById(k.getTenantId()).orElse(null);
            return AdminLicenseKeyDetailDto.builder()
                    .id(k.getId())
                    .tenantId(k.getTenantId())
                    .shopName(t != null ? t.getName() : k.getTenantId())
                    .maskedKey(k.getKeyMask())
                    .status(k.getKeyStatus().name())
                    .generatedBy(k.getGeneratedBy())
                    .generatedAt(k.getCreatedAt())
                    .expiresAt(k.getExpiresAt())
                    .activatedAt(k.getActivatedAt())
                    .paymentAmount(k.getPaymentRequest() != null ? k.getPaymentRequest().getAmount() : null)
                    .paymentStatus(k.getPaymentRequest() != null ? k.getPaymentRequest().getPaymentRequestStatus().name() : null)
                    .paymentRequestId(k.getPaymentRequestId())
                    .build();
        }).toList();

        return ResponseEntity.ok(ApiResponse.ok(dtos));
    }

    @GetMapping("/locks")
    public ResponseEntity<ApiResponse<List<ActivationLockDto>>> listActiveLocks() {
        List<ActivationLockDto> locks = licenseKeyManagementService.listActiveLocks();
        return ResponseEntity.ok(ApiResponse.ok(locks));
    }

    @PostMapping("/locks/{id}/unlock")
    public ResponseEntity<ApiResponse<String>> unlockActivation(
            @PathVariable Long id,
            @Valid @RequestBody UnlockActivationRequestDto dto,
            Authentication authentication
    ) {
        String adminUsername = authentication != null ? authentication.getName() : "SUPER_ADMIN";
        licenseKeyManagementService.unlockActivation(id, dto, adminUsername);
        return ResponseEntity.ok(ApiResponse.ok("Activation lock removed successfully"));
    }

    @PostMapping("/tenants/{tenantId}/suspend")
    public ResponseEntity<ApiResponse<String>> suspendTenantLicense(
            @PathVariable String tenantId,
            @Valid @RequestBody SuspendLicenseRequestDto dto,
            Authentication authentication
    ) {
        String adminUsername = authentication != null ? authentication.getName() : "SUPER_ADMIN";
        licenseService.suspendLicense(tenantId, dto.getReason(), adminUsername);
        return ResponseEntity.ok(ApiResponse.ok("License suspended successfully"));
    }

    @PostMapping("/tenants/{tenantId}/resume")
    public ResponseEntity<ApiResponse<String>> resumeTenantLicense(
            @PathVariable String tenantId,
            @Valid @RequestBody SuspendLicenseRequestDto dto,
            Authentication authentication
    ) {
        String adminUsername = authentication != null ? authentication.getName() : "SUPER_ADMIN";
        licenseService.removeSuspension(tenantId, dto.getReason(), adminUsername);
        return ResponseEntity.ok(ApiResponse.ok("License suspension removed successfully"));
    }

    @PostMapping("/tenants/{tenantId}/revoke")
    public ResponseEntity<ApiResponse<String>> revokeTenantLicense(
            @PathVariable String tenantId,
            @Valid @RequestBody SuspendLicenseRequestDto dto,
            Authentication authentication
    ) {
        String adminUsername = authentication != null ? authentication.getName() : "SUPER_ADMIN";
        licenseService.revokeLicense(tenantId, dto.getReason(), adminUsername);
        return ResponseEntity.ok(ApiResponse.ok("License revoked permanently"));
    }
}

