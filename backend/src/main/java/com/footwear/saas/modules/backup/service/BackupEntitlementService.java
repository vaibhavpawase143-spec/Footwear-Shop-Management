package com.footwear.saas.modules.backup.service;

import com.footwear.saas.modules.backup.dto.BackupEntitlementDto;
import com.footwear.saas.modules.backup.dto.StaffBackupPermissionDto;
import com.footwear.saas.modules.backup.entity.BackupPricingPlan;
import com.footwear.saas.modules.backup.entity.BackupSubscription;
import com.footwear.saas.modules.backup.entity.StaffBackupPermission;
import com.footwear.saas.modules.backup.repository.BackupPricingPlanRepository;
import com.footwear.saas.modules.backup.repository.BackupSubscriptionRepository;
import com.footwear.saas.modules.backup.repository.StaffBackupPermissionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

@Service
public class BackupEntitlementService {

    private static final Logger log = LoggerFactory.getLogger(BackupEntitlementService.class);

    private final BackupSubscriptionRepository subscriptionRepository;
    private final BackupPricingPlanRepository planRepository;
    private final StaffBackupPermissionRepository permissionRepository;
    private final Clock clock;

    public BackupEntitlementService(
            BackupSubscriptionRepository subscriptionRepository,
            BackupPricingPlanRepository planRepository,
            StaffBackupPermissionRepository permissionRepository,
            Clock clock
    ) {
        this.subscriptionRepository = subscriptionRepository;
        this.planRepository = planRepository;
        this.permissionRepository = permissionRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public BackupEntitlementDto getEntitlement(String tenantId) {
        Optional<BackupSubscription> subOpt = subscriptionRepository.findByTenantId(tenantId);
        if (subOpt.isEmpty()) {
            return BackupEntitlementDto.builder()
                    .status("NOT_PURCHASED")
                    .planCode(null)
                    .planName(null)
                    .storageLimitBytes(0L)
                    .storageUsedBytes(0L)
                    .freeRestoresRemaining(0)
                    .expiresAt(null)
                    .canBackup(false)
                    .canRestore(false)
                    .build();
        }

        BackupSubscription sub = subOpt.get();
        Instant now = clock.instant();
        String status = sub.getEntitlementStatus();

        if (("ACTIVE".equals(status) || "TRIAL".equals(status)) && sub.getExpiresAt() != null && sub.getExpiresAt().isBefore(now)) {
            status = "EXPIRED";
        }

        boolean active = "ACTIVE".equals(status) || "APPROVED".equals(status) || "TRIAL".equals(status);
        boolean storageWithinLimit = sub.getStorageLimitBytes() > 0 && sub.getStorageUsedBytes() < sub.getStorageLimitBytes();

        return BackupEntitlementDto.builder()
                .status(status)
                .planCode(sub.getPlan() != null ? sub.getPlan().getPlanCode() : null)
                .planName(sub.getPlan() != null ? sub.getPlan().getPlanName() : null)
                .storageLimitBytes(sub.getStorageLimitBytes())
                .storageUsedBytes(sub.getStorageUsedBytes())
                .freeRestoresRemaining(sub.getFreeRestoresRemaining())
                .expiresAt(sub.getExpiresAt())
                .canBackup(active && storageWithinLimit)
                .canRestore(active)
                .build();
    }

    @Transactional
    public void activateSubscription(String tenantId, BackupPricingPlan plan) {
        Instant now = clock.instant();
        Instant expiry = null;
        if ("MONTHLY".equalsIgnoreCase(plan.getBillingCycle())) {
            expiry = now.plus(java.time.Duration.ofDays(30));
        } else if ("YEARLY".equalsIgnoreCase(plan.getBillingCycle())) {
            expiry = now.plus(java.time.Duration.ofDays(365));
        }

        BackupSubscription sub = subscriptionRepository.findByTenantId(tenantId)
                .orElseGet(() -> BackupSubscription.builder()
                        .tenantId(tenantId)
                        .storageUsedBytes(0L)
                        .build());

        sub.setPlan(plan);
        sub.setEntitlementStatus("ACTIVE");
        sub.setStorageLimitBytes(plan.getStorageLimitBytes());
        sub.setFreeRestoresRemaining(plan.getFreeRestoresCount());
        sub.setExpiresAt(expiry);
        subscriptionRepository.save(sub);
        log.info("Activated backup subscription for tenant {}: plan={}, expires={}", tenantId, plan.getPlanCode(), expiry);
    }

    @Transactional
    public void updateStorageUsed(String tenantId, long additionalBytes) {
        subscriptionRepository.findByTenantId(tenantId).ifPresent(sub -> {
            long newTotal = Math.max(0, sub.getStorageUsedBytes() + additionalBytes);
            sub.setStorageUsedBytes(newTotal);
            subscriptionRepository.save(sub);
        });
    }

    @Transactional
    public boolean consumeFreeRestore(String tenantId) {
        Optional<BackupSubscription> subOpt = subscriptionRepository.findByTenantId(tenantId);
        if (subOpt.isPresent()) {
            BackupSubscription sub = subOpt.get();
            if (sub.getFreeRestoresRemaining() > 0) {
                sub.setFreeRestoresRemaining(sub.getFreeRestoresRemaining() - 1);
                subscriptionRepository.save(sub);
                return true;
            }
        }
        return false;
    }

    @Transactional(readOnly = true)
    public boolean checkStaffBackupPermission(String tenantId, Long userId, String action) {
        if (userId == null) return false;
        Optional<StaffBackupPermission> permOpt = permissionRepository.findByTenantIdAndUserId(tenantId, userId);
        if (permOpt.isEmpty()) {
            return false; // Default OFF
        }
        StaffBackupPermission perm = permOpt.get();
        return switch (action.toUpperCase()) {
            case "HISTORY" -> Boolean.TRUE.equals(perm.getCanViewHistory());
            case "BACKUP" -> Boolean.TRUE.equals(perm.getCanManualBackup());
            case "DOWNLOAD" -> Boolean.TRUE.equals(perm.getCanDownload());
            case "RESTORE" -> Boolean.TRUE.equals(perm.getCanRestore());
            case "DELETE" -> Boolean.TRUE.equals(perm.getCanDelete());
            default -> false;
        };
    }
}
