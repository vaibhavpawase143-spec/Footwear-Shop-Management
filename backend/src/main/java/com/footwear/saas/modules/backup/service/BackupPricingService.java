package com.footwear.saas.modules.backup.service;

import com.footwear.saas.modules.backup.dto.*;
import com.footwear.saas.modules.backup.entity.BackupPaymentRequest;
import com.footwear.saas.modules.backup.entity.BackupPricingPlan;
import com.footwear.saas.modules.backup.entity.StaffBackupPermission;
import com.footwear.saas.modules.backup.repository.BackupPaymentRequestRepository;
import com.footwear.saas.modules.backup.repository.BackupPricingPlanRepository;
import com.footwear.saas.modules.backup.repository.StaffBackupPermissionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;

@Service
public class BackupPricingService {

    private static final Logger log = LoggerFactory.getLogger(BackupPricingService.class);

    private final BackupPricingPlanRepository planRepository;
    private final BackupPaymentRequestRepository paymentRequestRepository;
    private final BackupEntitlementService entitlementService;
    private final StaffBackupPermissionRepository staffPermissionRepository;
    private final Clock clock;

    public BackupPricingService(
            BackupPricingPlanRepository planRepository,
            BackupPaymentRequestRepository paymentRequestRepository,
            BackupEntitlementService entitlementService,
            StaffBackupPermissionRepository staffPermissionRepository,
            Clock clock
    ) {
        this.planRepository = planRepository;
        this.paymentRequestRepository = paymentRequestRepository;
        this.entitlementService = entitlementService;
        this.staffPermissionRepository = staffPermissionRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<BackupPricingPlan> getActivePlans() {
        return planRepository.findByIsActiveTrueOrderByPriceInrAsc();
    }

    @Transactional(readOnly = true)
    public List<BackupPricingPlan> getAllPlans() {
        return planRepository.findAll();
    }

    @Transactional
    public BackupPricingPlan createOrUpdatePlan(BackupPricingPlan plan) {
        return planRepository.save(plan);
    }

    @Transactional
    public BackupPaymentRequest submitPaymentRequest(String tenantId, BackupPaymentSubmitDto dto) {
        BackupPricingPlan plan = planRepository.findById(dto.getPlanId())
                .orElseThrow(() -> new IllegalArgumentException("Plan not found"));

        if (paymentRequestRepository.existsByPaymentMethodAndTransactionReferenceIgnoreCase(dto.getPaymentMethod(), dto.getTransactionReference())) {
            throw new IllegalArgumentException("A payment request with this transaction reference already exists");
        }

        BackupPaymentRequest req = BackupPaymentRequest.builder()
                .tenantId(tenantId)
                .plan(plan)
                .amount(dto.getAmount())
                .paymentMethod(dto.getPaymentMethod().toUpperCase())
                .transactionReference(dto.getTransactionReference().trim())
                .paymentDate(dto.getPaymentDate())
                .screenshotPath(dto.getScreenshotPath())
                .status("PENDING")
                .build();

        return paymentRequestRepository.save(req);
    }

    @Transactional(readOnly = true)
    public List<BackupPaymentRequest> getTenantPaymentRequests(String tenantId) {
        return paymentRequestRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);
    }

    @Transactional(readOnly = true)
    public List<BackupPaymentRequest> getPendingPaymentRequests() {
        return paymentRequestRepository.findByStatusOrderByCreatedAtAsc("PENDING");
    }

    @Transactional
    public BackupPaymentRequest verifyPayment(BackupPaymentVerifyDto dto, String adminUsername) {
        BackupPaymentRequest req = paymentRequestRepository.findById(dto.getPaymentRequestId())
                .orElseThrow(() -> new IllegalArgumentException("Payment request not found"));

        if (!"PENDING".equals(req.getStatus())) {
            throw new IllegalStateException("Payment request is already processed: " + req.getStatus());
        }

        req.setStatus(dto.getStatus().toUpperCase());
        req.setVerifiedBy(adminUsername);
        req.setVerifiedAt(clock.instant());

        if ("APPROVED".equalsIgnoreCase(dto.getStatus())) {
            req.setVerifiedTransactionReference(dto.getVerifiedTransactionReference());
            entitlementService.activateSubscription(req.getTenantId(), req.getPlan());
            log.info("Super admin {} approved backup payment request {}", adminUsername, req.getId());
        } else {
            req.setRejectionReason(dto.getRejectionReason());
            log.info("Super admin {} rejected backup payment request {}", adminUsername, req.getId());
        }

        return paymentRequestRepository.save(req);
    }

    @Transactional(readOnly = true)
    public List<StaffBackupPermissionDto> getStaffPermissions(String tenantId) {
        List<StaffBackupPermission> perms = staffPermissionRepository.findByTenantId(tenantId);
        List<StaffBackupPermissionDto> dtos = new ArrayList<>();
        for (StaffBackupPermission p : perms) {
            dtos.add(StaffBackupPermissionDto.builder()
                    .userId(p.getUserId())
                    .canViewHistory(Boolean.TRUE.equals(p.getCanViewHistory()))
                    .canManualBackup(Boolean.TRUE.equals(p.getCanManualBackup()))
                    .canDownload(Boolean.TRUE.equals(p.getCanDownload()))
                    .canRestore(Boolean.TRUE.equals(p.getCanRestore()))
                    .canDelete(Boolean.TRUE.equals(p.getCanDelete()))
                    .canReceiveNotifications(Boolean.TRUE.equals(p.getCanReceiveNotifications()))
                    .build());
        }
        return dtos;
    }

    @Transactional
    public StaffBackupPermission saveStaffPermission(String tenantId, StaffBackupPermissionDto dto) {
        StaffBackupPermission perm = staffPermissionRepository.findByTenantIdAndUserId(tenantId, dto.getUserId())
                .orElseGet(() -> StaffBackupPermission.builder()
                        .tenantId(tenantId)
                        .userId(dto.getUserId())
                        .build());

        perm.setCanViewHistory(dto.isCanViewHistory());
        perm.setCanManualBackup(dto.isCanManualBackup());
        perm.setCanDownload(dto.isCanDownload());
        perm.setCanRestore(dto.isCanRestore());
        perm.setCanDelete(dto.isCanDelete());
        perm.setCanReceiveNotifications(dto.isCanReceiveNotifications());
        return staffPermissionRepository.save(perm);
    }
}
