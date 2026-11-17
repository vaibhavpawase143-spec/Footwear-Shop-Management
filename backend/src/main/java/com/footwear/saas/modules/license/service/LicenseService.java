package com.footwear.saas.modules.license.service;

import com.footwear.saas.common.exception.ResourceNotFoundException;
import com.footwear.saas.modules.license.dto.LicenseStatusDto;
import com.footwear.saas.modules.license.entity.LicenseAction;
import com.footwear.saas.modules.license.entity.LicenseAuditLog;
import com.footwear.saas.modules.license.entity.LicensePlan;
import com.footwear.saas.modules.license.entity.LicenseStatus;
import com.footwear.saas.modules.license.entity.TenantLicense;
import com.footwear.saas.modules.license.repository.LicenseAuditLogRepository;
import com.footwear.saas.modules.license.repository.LicensePlanRepository;
import com.footwear.saas.modules.license.repository.TenantLicenseRepository;
import com.footwear.saas.modules.tenant.entity.Tenant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

@Service
public class LicenseService {

    private static final Logger log = LoggerFactory.getLogger(LicenseService.class);
    public static final String DEFAULT_PLAN_CODE = "YEARLY";

    private final TenantLicenseRepository tenantLicenseRepository;
    private final LicensePlanRepository licensePlanRepository;
    private final LicenseAuditLogRepository licenseAuditLogRepository;
    private final Clock clock;

    public LicenseService(
            TenantLicenseRepository tenantLicenseRepository,
            LicensePlanRepository licensePlanRepository,
            LicenseAuditLogRepository licenseAuditLogRepository,
            Clock clock
    ) {
        this.tenantLicenseRepository = tenantLicenseRepository;
        this.licensePlanRepository = licensePlanRepository;
        this.licenseAuditLogRepository = licenseAuditLogRepository;
        this.clock = clock;
    }

    /**
     * Initializes the automatic 7-day Free Trial for a newly registered tenant.
     * Guaranteed to execute within the tenant onboarding transaction.
     */
    @Transactional
    public TenantLicense initializeTrial(Tenant tenant, Instant registrationTime) {
        String tenantId = tenant.getId();

        Optional<TenantLicense> existing = tenantLicenseRepository.findByTenantId(tenantId);
        if (existing.isPresent()) {
            log.info("Tenant '{}' already has a license record, skipping trial initialization", tenantId);
            return existing.get();
        }

        LicensePlan plan = licensePlanRepository.findByPlanCode(DEFAULT_PLAN_CODE)
                .orElseThrow(() -> new ResourceNotFoundException("Default license plan '" + DEFAULT_PLAN_CODE + "' not found"));

        Instant trialStarted = (registrationTime != null) ? registrationTime : clock.instant();
        int trialDays = (plan.getTrialDays() != null && plan.getTrialDays() > 0) ? plan.getTrialDays() : 7;
        int graceDays = (plan.getGracePeriodDays() != null && plan.getGracePeriodDays() > 0) ? plan.getGracePeriodDays() : 3;

        Instant trialExpires = trialStarted.plus(trialDays, ChronoUnit.DAYS);
        Instant graceEnds = trialExpires.plus(graceDays, ChronoUnit.DAYS);

        TenantLicense license = TenantLicense.builder()
                .tenantId(tenantId)
                .licensePlan(plan)
                .licenseStatus(LicenseStatus.TRIAL_ACTIVE)
                .trialStartedAt(trialStarted)
                .trialExpiresAt(trialExpires)
                .gracePeriodEndsAt(graceEnds)
                .activatedBy("SYSTEM")
                .build();

        license = tenantLicenseRepository.save(license);

        // Record immutable audit log
        LicenseAuditLog auditLog = LicenseAuditLog.builder()
                .tenantId(tenantId)
                .licenseId(license.getId())
                .action(LicenseAction.TRIAL_STARTED)
                .previousStatus(null)
                .newStatus(LicenseStatus.TRIAL_ACTIVE.name())
                .performedBy("SYSTEM")
                .details("Free " + trialDays + "-day trial started automatically upon shop registration.")
                .build();

        licenseAuditLogRepository.save(auditLog);
        log.info("Initialized 7-day trial for tenant '{}', expires at {}", tenantId, trialExpires);

        return license;
    }

    /**
     * Evaluates effective license status based on current clock instant and idempotently updates database and audit logs.
     */
    @Transactional
    public TenantLicense evaluateAndSyncLicenseStatus(String tenantId) {
        Optional<TenantLicense> licenseOpt = tenantLicenseRepository.findByTenantId(tenantId);
        if (licenseOpt.isEmpty()) {
            return null;
        }

        TenantLicense license = licenseOpt.get();
        LicenseStatus currentStatus = license.getLicenseStatus();

        // Respect administrative terminal overrides
        if (currentStatus == LicenseStatus.REVOKED || currentStatus == LicenseStatus.SUSPENDED) {
            return license;
        }

        Instant now = clock.instant();
        LicenseStatus effectiveStatus = computeEffectiveStatus(license, now);

        if (effectiveStatus != currentStatus) {
            log.info("License status transition for tenant '{}': {} -> {}", tenantId, currentStatus, effectiveStatus);
            license.setLicenseStatus(effectiveStatus);
            license = tenantLicenseRepository.save(license);

            recordTransitionAuditLogs(license, currentStatus, effectiveStatus);
        }

        return license;
    }

    /**
     * Determines effective status based on time boundaries.
     */
    private LicenseStatus computeEffectiveStatus(TenantLicense license, Instant now) {
        // If paid license is present
        if (license.getPaidExpiresAt() != null) {
            if (now.isBefore(license.getPaidExpiresAt())) {
                return LicenseStatus.ACTIVE;
            } else if (license.getGracePeriodEndsAt() != null && now.isBefore(license.getGracePeriodEndsAt())) {
                return LicenseStatus.GRACE_PERIOD;
            } else {
                return LicenseStatus.EXPIRED;
            }
        }

        // Trial license
        if (license.getTrialExpiresAt() != null && now.isBefore(license.getTrialExpiresAt())) {
            return LicenseStatus.TRIAL_ACTIVE;
        } else if (license.getGracePeriodEndsAt() != null && now.isBefore(license.getGracePeriodEndsAt())) {
            return LicenseStatus.GRACE_PERIOD;
        } else {
            return LicenseStatus.EXPIRED;
        }
    }

    /**
     * Records transition audit log idempotently based on previous and current status.
     */
    private void recordTransitionAuditLogs(TenantLicense license, LicenseStatus previous, LicenseStatus current) {
        if (previous == LicenseStatus.TRIAL_ACTIVE) {
            licenseAuditLogRepository.save(LicenseAuditLog.builder()
                    .tenantId(license.getTenantId())
                    .licenseId(license.getId())
                    .action(LicenseAction.TRIAL_EXPIRED)
                    .previousStatus(previous.name())
                    .newStatus(current.name())
                    .performedBy("SYSTEM")
                    .details("7-day trial period expired.")
                    .build());
        }

        if (current == LicenseStatus.GRACE_PERIOD) {
            licenseAuditLogRepository.save(LicenseAuditLog.builder()
                    .tenantId(license.getTenantId())
                    .licenseId(license.getId())
                    .action(LicenseAction.GRACE_PERIOD_STARTED)
                    .previousStatus(previous.name())
                    .newStatus(current.name())
                    .performedBy("SYSTEM")
                    .details("3-day grace period started.")
                    .build());
        } else if (current == LicenseStatus.EXPIRED) {
            licenseAuditLogRepository.save(LicenseAuditLog.builder()
                    .tenantId(license.getTenantId())
                    .licenseId(license.getId())
                    .action(LicenseAction.LICENSE_EXPIRED)
                    .previousStatus(previous.name())
                    .newStatus(current.name())
                    .performedBy("SYSTEM")
                    .details("Grace period ended. License is expired.")
                    .build());
        }
    }

    /**
     * Returns the sanitized, real-time license status for a given tenant.
     */
    @Transactional
    public LicenseStatusDto getLicenseStatus(String tenantId) {
        // Sync status if boundary passed
        evaluateAndSyncLicenseStatus(tenantId);

        TenantLicense license = tenantLicenseRepository.findByTenantIdWithPlan(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("No license found for tenant: " + tenantId));

        Instant now = clock.instant();
        LicenseStatus status = license.getLicenseStatus();

        long remainingDays = 0;
        if (status == LicenseStatus.TRIAL_ACTIVE && license.getTrialExpiresAt() != null) {
            long diffSec = license.getTrialExpiresAt().getEpochSecond() - now.getEpochSecond();
            remainingDays = diffSec > 0 ? (diffSec + 86399) / 86400 : 0;
        } else if (status == LicenseStatus.ACTIVE && license.getPaidExpiresAt() != null) {
            long diffSec = license.getPaidExpiresAt().getEpochSecond() - now.getEpochSecond();
            remainingDays = diffSec > 0 ? (diffSec + 86399) / 86400 : 0;
        } else if (status == LicenseStatus.GRACE_PERIOD && license.getGracePeriodEndsAt() != null) {
            long diffSec = license.getGracePeriodEndsAt().getEpochSecond() - now.getEpochSecond();
            remainingDays = diffSec > 0 ? (diffSec + 86399) / 86400 : 0;
        }

        boolean inGrace = status == LicenseStatus.GRACE_PERIOD;
        boolean writeAllowed = (status == LicenseStatus.TRIAL_ACTIVE
                || status == LicenseStatus.ACTIVE
                || status == LicenseStatus.GRACE_PERIOD);

        return LicenseStatusDto.builder()
                .tenantId(license.getTenantId())
                .licenseStatus(status.name())
                .planCode(license.getLicensePlan().getPlanCode())
                .planName(license.getLicensePlan().getPlanName())
                .trialStartedAt(license.getTrialStartedAt())
                .trialExpiresAt(license.getTrialExpiresAt())
                .gracePeriodEndsAt(license.getGracePeriodEndsAt())
                .paidActivatedAt(license.getPaidActivatedAt())
                .paidExpiresAt(license.getPaidExpiresAt())
                .remainingDays(remainingDays)
                .inGracePeriod(inGrace)
                .renewalAllowed(true)
                .writeOperationsAllowed(writeAllowed)
                .serverTime(now)
                .build();
    }

    /**
     * Suspends a tenant's license (Super Admin only).
     */
    @Transactional
    public void suspendLicense(String tenantId, String reason, String adminUsername) {
        if (reason == null || reason.trim().isBlank()) {
            throw new com.footwear.saas.common.exception.BusinessRuleViolationException("Suspension reason is mandatory.");
        }

        TenantLicense license = tenantLicenseRepository.findByTenantId(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("No license found for tenant: " + tenantId));

        LicenseStatus prev = license.getLicenseStatus();
        license.setLicenseStatus(LicenseStatus.SUSPENDED);
        tenantLicenseRepository.save(license);

        licenseAuditLogRepository.save(LicenseAuditLog.builder()
                .tenantId(tenantId)
                .licenseId(license.getId())
                .action(LicenseAction.LICENSE_SUSPENDED)
                .previousStatus(prev.name())
                .newStatus(LicenseStatus.SUSPENDED.name())
                .performedBy(adminUsername)
                .details("Suspended by Super Admin. Reason: " + reason.trim())
                .build());

        log.info("Tenant '{}' license suspended by '{}'. Reason: {}", tenantId, adminUsername, reason);
    }

    /**
     * Removes suspension from a tenant's license (Super Admin only).
     * If previously expired, requires a new license key rather than restoring active status.
     */
    @Transactional
    public void removeSuspension(String tenantId, String reason, String adminUsername) {
        if (reason == null || reason.trim().isBlank()) {
            throw new com.footwear.saas.common.exception.BusinessRuleViolationException("Reason for removing suspension is mandatory.");
        }

        TenantLicense license = tenantLicenseRepository.findByTenantId(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("No license found for tenant: " + tenantId));

        if (license.getLicenseStatus() != LicenseStatus.SUSPENDED) {
            throw new com.footwear.saas.common.exception.BusinessRuleViolationException("License is not currently SUSPENDED.");
        }

        Instant now = clock.instant();
        LicenseStatus effectiveStatus = computeEffectiveStatus(license, now);

        license.setLicenseStatus(effectiveStatus);
        tenantLicenseRepository.save(license);

        licenseAuditLogRepository.save(LicenseAuditLog.builder()
                .tenantId(tenantId)
                .licenseId(license.getId())
                .action(LicenseAction.LICENSE_EXTENDED)
                .previousStatus(LicenseStatus.SUSPENDED.name())
                .newStatus(effectiveStatus.name())
                .performedBy(adminUsername)
                .details("Suspension removed by Super Admin. Restored to status: " + effectiveStatus + ". Reason: " + reason.trim())
                .build());

        log.info("Tenant '{}' suspension removed by '{}'. New status: {}", tenantId, adminUsername, effectiveStatus);
    }

    /**
     * Permanently revokes a tenant's license (Super Admin only).
     */
    @Transactional
    public void revokeLicense(String tenantId, String reason, String adminUsername) {
        if (reason == null || reason.trim().isBlank()) {
            throw new com.footwear.saas.common.exception.BusinessRuleViolationException("Revocation reason is mandatory.");
        }

        TenantLicense license = tenantLicenseRepository.findByTenantId(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("No license found for tenant: " + tenantId));

        LicenseStatus prev = license.getLicenseStatus();
        license.setLicenseStatus(LicenseStatus.REVOKED);
        tenantLicenseRepository.save(license);

        licenseAuditLogRepository.save(LicenseAuditLog.builder()
                .tenantId(tenantId)
                .licenseId(license.getId())
                .action(LicenseAction.LICENSE_REVOKED)
                .previousStatus(prev.name())
                .newStatus(LicenseStatus.REVOKED.name())
                .performedBy(adminUsername)
                .details("Permanently revoked by Super Admin. Reason: " + reason.trim())
                .build());

        log.info("Tenant '{}' license revoked by '{}'. Reason: {}", tenantId, adminUsername, reason);
    }
}
