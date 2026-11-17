package com.footwear.saas.modules.license.service;

import com.footwear.saas.modules.license.entity.LicenseAction;
import com.footwear.saas.modules.license.entity.LicenseAuditLog;
import com.footwear.saas.modules.license.entity.LicenseStatus;
import com.footwear.saas.modules.license.entity.TenantLicense;
import com.footwear.saas.modules.license.repository.LicenseAuditLogRepository;
import com.footwear.saas.modules.license.repository.LicenseNotificationRepository;
import com.footwear.saas.modules.license.repository.TenantLicenseRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class LicenseLifecycleScheduler {

    private static final Logger log = LoggerFactory.getLogger(LicenseLifecycleScheduler.class);

    private final TenantLicenseRepository tenantLicenseRepository;
    private final LicenseAuditLogRepository auditLogRepository;
    private final LicenseNotificationService notificationService;
    private final LicenseNotificationRepository notificationRepository;
    private final Clock clock;

    public LicenseLifecycleScheduler(
            TenantLicenseRepository tenantLicenseRepository,
            LicenseAuditLogRepository auditLogRepository,
            LicenseNotificationService notificationService,
            LicenseNotificationRepository notificationRepository,
            Clock clock
    ) {
        this.tenantLicenseRepository = tenantLicenseRepository;
        this.auditLogRepository = auditLogRepository;
        this.notificationService = notificationService;
        this.notificationRepository = notificationRepository;
        this.clock = clock;
    }

    /**
     * Runs daily at midnight IST (or hourly for test environments).
     * Evaluates license status transitions, grace periods, and dispatches renewal reminders idempotently.
     */
    @Scheduled(cron = "0 0 * * * *") // Every hour
    @Transactional
    public void processLicenseLifecycle() {
        Instant now = clock.instant();
        log.info("Starting scheduled license lifecycle evaluation at {}", now);

        List<TenantLicense> allLicenses = tenantLicenseRepository.findAll();
        for (TenantLicense license : allLicenses) {
            try {
                evaluateLicenseAndDispatchReminders(license, now);
            } catch (Exception e) {
                log.error("Error evaluating lifecycle for tenant '{}': {}", license.getTenantId(), e.getMessage());
            }
        }
    }

    @Transactional
    public void evaluateLicenseAndDispatchReminders(TenantLicense license, Instant now) {
        String tenantId = license.getTenantId();
        LicenseStatus currentStatus = license.getLicenseStatus();

        // Terminal overrides (SUSPENDED or REVOKED)
        if (currentStatus == LicenseStatus.REVOKED || currentStatus == LicenseStatus.SUSPENDED) {
            return;
        }

        // 1. Process Paid Active License
        if (currentStatus == LicenseStatus.ACTIVE && license.getPaidExpiresAt() != null) {
            Instant expiry = license.getPaidExpiresAt();

            if (now.isAfter(expiry)) {
                // Paid license expired -> enter GRACE_PERIOD if within 3 grace days
                Instant graceEnds = license.getGracePeriodEndsAt();
                if (graceEnds != null && now.isBefore(graceEnds)) {
                    transitionStatus(license, LicenseStatus.GRACE_PERIOD, "Paid subscription period expired. 3-day grace period active.", now);
                    sendNotificationOnce(tenantId, "GRACE_PERIOD_STARTED", "Grace Period Started",
                            "Your license has expired. You are currently in a 3-day grace period. Please renew immediately to prevent suspension.");
                } else {
                    transitionStatus(license, LicenseStatus.EXPIRED, "Paid subscription and grace period ended. License expired.", now);
                    sendNotificationOnce(tenantId, "LICENSE_EXPIRED", "License Expired",
                            "Your license has expired. Business operations are blocked. Please submit renewal payment to reactivate.");
                }
            } else {
                // Still active: send renewal reminders at 30d, 15d, 7d, 3d, 1d, 0d
                long daysRemaining = ChronoUnit.DAYS.between(now, expiry);
                checkAndSendReminder(tenantId, daysRemaining, expiry);
            }
        }

        // 2. Process Free Trial License
        else if (currentStatus == LicenseStatus.TRIAL_ACTIVE && license.getTrialExpiresAt() != null) {
            Instant trialExpiry = license.getTrialExpiresAt();

            if (now.isAfter(trialExpiry)) {
                Instant graceEnds = license.getGracePeriodEndsAt();
                if (graceEnds != null && now.isBefore(graceEnds)) {
                    transitionStatus(license, LicenseStatus.GRACE_PERIOD, "Free trial expired. 3-day grace period active.", now);
                    sendNotificationOnce(tenantId, "TRIAL_EXPIRED", "Free Trial Expired",
                            "Your 7-day free trial has expired. 3-day grace period active. Submit renewal payment to continue.");
                } else {
                    transitionStatus(license, LicenseStatus.EXPIRED, "Free trial and grace period ended.", now);
                    sendNotificationOnce(tenantId, "LICENSE_EXPIRED", "Free Trial & Grace Period Ended",
                            "Your free trial has expired. Please submit renewal payment to activate your shop.");
                }
            }
        }

        // 3. Process Grace Period Ending
        else if (currentStatus == LicenseStatus.GRACE_PERIOD && license.getGracePeriodEndsAt() != null) {
            Instant graceEnds = license.getGracePeriodEndsAt();

            if (now.isAfter(graceEnds)) {
                transitionStatus(license, LicenseStatus.EXPIRED, "Grace period ended. License is EXPIRED.", now);
                sendNotificationOnce(tenantId, "GRACE_PERIOD_ENDED", "Grace Period Ended",
                        "Your 3-day grace period has ended. License is expired. Historical data export and renewal payment remain available.");
            } else {
                // Check if on final day of grace period
                long daysToGraceEnd = ChronoUnit.DAYS.between(now, graceEnds);
                if (daysToGraceEnd <= 1) {
                    sendNotificationOnce(tenantId, "GRACE_PERIOD_FINAL_DAY", "Final Day of Grace Period",
                            "Today is the final day of your grace period. Submit payment immediately.");
                }
            }
        }
    }

    private void checkAndSendReminder(String tenantId, long daysRemaining, Instant expiry) {
        if (daysRemaining == 30) {
            sendNotificationOnce(tenantId, "RENEWAL_REMINDER_30D", "License Renewal: 30 Days Remaining",
                    "Your annual footwear shop license will expire in 30 days (" + expiry + "). Please plan your renewal payment.");
        } else if (daysRemaining == 15) {
            sendNotificationOnce(tenantId, "RENEWAL_REMINDER_15D", "License Renewal: 15 Days Remaining",
                    "Your annual footwear shop license will expire in 15 days (" + expiry + "). Submit your renewal payment soon.");
        } else if (daysRemaining == 7) {
            sendNotificationOnce(tenantId, "RENEWAL_REMINDER_7D", "License Renewal: 7 Days Remaining",
                    "Your annual footwear shop license will expire in 7 days (" + expiry + ").");
        } else if (daysRemaining == 3) {
            sendNotificationOnce(tenantId, "RENEWAL_REMINDER_3D", "License Renewal: 3 Days Remaining",
                    "URGENT: Your annual license will expire in 3 days (" + expiry + ").");
        } else if (daysRemaining == 1) {
            sendNotificationOnce(tenantId, "RENEWAL_REMINDER_1D", "License Renewal: 1 Day Remaining",
                    "CRITICAL: Tomorrow is the last day of your active license (" + expiry + ").");
        } else if (daysRemaining == 0) {
            sendNotificationOnce(tenantId, "RENEWAL_REMINDER_0D", "License Expires Today",
                    "Your license expires today at 23:59:59 IST. Submit payment now to avoid service interruption.");
        }
    }

    private void transitionStatus(TenantLicense license, LicenseStatus newStatus, String details, Instant now) {
        LicenseStatus oldStatus = license.getLicenseStatus();
        license.setLicenseStatus(newStatus);
        tenantLicenseRepository.save(license);

        auditLogRepository.save(LicenseAuditLog.builder()
                .tenantId(license.getTenantId())
                .licenseId(license.getId())
                .action(newStatus == LicenseStatus.GRACE_PERIOD ? LicenseAction.GRACE_PERIOD_STARTED : LicenseAction.LICENSE_EXPIRED)
                .previousStatus(oldStatus.name())
                .newStatus(newStatus.name())
                .performedBy("SYSTEM_SCHEDULER")
                .details(details)
                .build());

        log.info("Scheduler transitioned tenant '{}' license status: {} -> {}", license.getTenantId(), oldStatus, newStatus);
    }

    private void sendNotificationOnce(String tenantId, String type, String title, String message) {
        if (!notificationRepository.existsByTenantIdAndNotificationTypeAndChannel(tenantId, type, "DASHBOARD")) {
            notificationService.createDashboardNotification(tenantId, type, title, message);
            notificationService.createEmailNotification(tenantId, "owner@" + tenantId + ".com", type, title, message);
        }
    }
}

