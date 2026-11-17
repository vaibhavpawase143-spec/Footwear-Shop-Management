package com.footwear.saas.modules.license.service;

import com.footwear.saas.modules.license.entity.*;
import com.footwear.saas.modules.license.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Service
public class LicenseSecurityService {

    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final int ALERT_FAILED_ATTEMPTS = 3;
    private static final int LOCKOUT_MINUTES = 30;

    private final LicenseActivationAttemptRepository attemptRepository;
    private final LicenseActivationLockRepository lockRepository;
    private final LicenseAuditLogRepository auditLogRepository;
    private final LicenseNotificationService notificationService;

    public LicenseSecurityService(
            LicenseActivationAttemptRepository attemptRepository,
            LicenseActivationLockRepository lockRepository,
            LicenseAuditLogRepository auditLogRepository,
            LicenseNotificationService notificationService
    ) {
        this.attemptRepository = attemptRepository;
        this.lockRepository = lockRepository;
        this.auditLogRepository = auditLogRepository;
        this.notificationService = notificationService;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordFailedActivationAttempt(String tenantId, String clientIp, Instant now, String username) {
        attemptRepository.save(LicenseActivationAttempt.builder()
                .tenantId(tenantId)
                .ipAddress(clientIp)
                .success(false)
                .failureReason("INVALID_KEY_OR_EXPIRED")
                .build());

        auditLogRepository.save(LicenseAuditLog.builder()
                .tenantId(tenantId)
                .action(LicenseAction.ACTIVATION_FAILED)
                .performedBy(username)
                .ipAddress(clientIp)
                .details("Failed license key activation attempt from IP: " + clientIp)
                .build());

        Instant threshold = now.minus(LOCKOUT_MINUTES, ChronoUnit.MINUTES);
        long tenantFails = attemptRepository.countFailedAttemptsByTenantSince(tenantId, threshold);
        long ipFails = attemptRepository.countFailedAttemptsByIpSince(clientIp, threshold);

        if (tenantFails == ALERT_FAILED_ATTEMPTS || ipFails == ALERT_FAILED_ATTEMPTS) {
            notificationService.createDashboardNotification(
                    tenantId,
                    "SECURITY_ALERT",
                    "Suspicious License Activation Activity",
                    "Store '" + tenantId + "' or IP '" + clientIp + "' has recorded 3 consecutive failed activation attempts."
            );
            auditLogRepository.save(LicenseAuditLog.builder()
                    .tenantId(tenantId)
                    .action(LicenseAction.SECURITY_ALERT)
                    .performedBy("SYSTEM")
                    .ipAddress(clientIp)
                    .details("Suspicious activation activity detected: 3 failed attempts in 30 minutes.")
                    .build());
        }

        if (tenantFails >= MAX_FAILED_ATTEMPTS || ipFails >= MAX_FAILED_ATTEMPTS) {
            Instant lockedUntil = now.plus(LOCKOUT_MINUTES, ChronoUnit.MINUTES);
            LicenseActivationLock lock = LicenseActivationLock.builder()
                    .tenantId(tenantId)
                    .ipAddress(clientIp)
                    .failedAttempts((int) Math.max(tenantFails, ipFails))
                    .lockedAt(now)
                    .lockedUntil(lockedUntil)
                    .isActive(true)
                    .build();

            lockRepository.save(lock);

            auditLogRepository.save(LicenseAuditLog.builder()
                    .tenantId(tenantId)
                    .action(LicenseAction.ACTIVATION_LOCKED)
                    .performedBy("SYSTEM")
                    .ipAddress(clientIp)
                    .details("Activation locked for 30 minutes until " + lockedUntil + " due to " + lock.getFailedAttempts() + " failed attempts.")
                    .build());

            notificationService.createDashboardNotification(
                    tenantId,
                    "ACTIVATION_LOCKED",
                    "Activation Locked: " + tenantId,
                    "Activation lockout triggered for 30 minutes due to 5 failed activation attempts."
            );
        }
    }
}

