package com.footwear.saas.modules.backup.controller;

import com.footwear.saas.common.response.ApiResponse;
import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.backup.dto.BackupPaymentVerifyDto;
import com.footwear.saas.modules.backup.entity.BackupPaymentRequest;
import com.footwear.saas.modules.backup.entity.BackupPricingPlan;
import com.footwear.saas.modules.backup.service.BackupPricingService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/backup")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class SuperAdminBackupController {

    private final BackupPricingService pricingService;

    public SuperAdminBackupController(BackupPricingService pricingService) {
        this.pricingService = pricingService;
    }

    @GetMapping("/plans")
    public ResponseEntity<ApiResponse<List<BackupPricingPlan>>> getAllPlans() {
        return ResponseEntity.ok(ApiResponse.ok(pricingService.getAllPlans()));
    }

    @PostMapping("/plans")
    public ResponseEntity<ApiResponse<BackupPricingPlan>> savePlan(@Valid @RequestBody BackupPricingPlan plan) {
        BackupPricingPlan saved = pricingService.createOrUpdatePlan(plan);
        return ResponseEntity.ok(ApiResponse.ok("Backup plan saved successfully", saved));
    }

    @GetMapping("/payments/pending")
    public ResponseEntity<ApiResponse<List<BackupPaymentRequest>>> getPendingPayments() {
        return ResponseEntity.ok(ApiResponse.ok(pricingService.getPendingPaymentRequests()));
    }

    @PostMapping("/payments/verify")
    public ResponseEntity<ApiResponse<BackupPaymentRequest>> verifyPayment(
            @Valid @RequestBody BackupPaymentVerifyDto dto,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        BackupPaymentRequest verified = pricingService.verifyPayment(dto, principal.getUsername());
        return ResponseEntity.ok(ApiResponse.ok("Payment processed successfully", verified));
    }
}
