package com.footwear.saas.modules.license.service;

import com.footwear.saas.common.exception.BusinessRuleViolationException;
import com.footwear.saas.common.exception.ResourceConflictException;
import com.footwear.saas.common.exception.ResourceNotFoundException;
import com.footwear.saas.modules.license.dto.*;
import com.footwear.saas.modules.license.entity.*;
import com.footwear.saas.modules.license.repository.*;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

@Service
public class LicenseKeyManagementService {

    private static final Logger log = LoggerFactory.getLogger(LicenseKeyManagementService.class);
    public static final ZoneId IST_ZONE = ZoneId.of("Asia/Kolkata");
    public static final int ACTIVATION_DEADLINE_DAYS = 30;
    public static final int LOCKOUT_MINUTES = 30;
    public static final int MAX_FAILED_ATTEMPTS = 5;
    public static final int ALERT_FAILED_ATTEMPTS = 3;

    private final LicenseKeyRepository licenseKeyRepository;
    private final LicenseKeyRegenerationRepository regenerationRepository;
    private final LicenseActivationAttemptRepository attemptRepository;
    private final LicenseActivationLockRepository lockRepository;
    private final LicensePaymentRequestRepository paymentRequestRepository;
    private final TenantLicenseRepository tenantLicenseRepository;
    private final LicenseAuditLogRepository auditLogRepository;
    private final TenantRepository tenantRepository;
    private final LicenseKeyGenerator keyGenerator;
    private final LicenseNotificationService notificationService;
    private final LicenseSecurityService licenseSecurityService;
    private final Clock clock;

    public LicenseKeyManagementService(
            LicenseKeyRepository licenseKeyRepository,
            LicenseKeyRegenerationRepository regenerationRepository,
            LicenseActivationAttemptRepository attemptRepository,
            LicenseActivationLockRepository lockRepository,
            LicensePaymentRequestRepository paymentRequestRepository,
            TenantLicenseRepository tenantLicenseRepository,
            LicenseAuditLogRepository auditLogRepository,
            TenantRepository tenantRepository,
            LicenseKeyGenerator keyGenerator,
            LicenseNotificationService notificationService,
            LicenseSecurityService licenseSecurityService,
            Clock clock
    ) {
        this.licenseKeyRepository = licenseKeyRepository;
        this.regenerationRepository = regenerationRepository;
        this.attemptRepository = attemptRepository;
        this.lockRepository = lockRepository;
        this.paymentRequestRepository = paymentRequestRepository;
        this.tenantLicenseRepository = tenantLicenseRepository;
        this.auditLogRepository = auditLogRepository;
        this.tenantRepository = tenantRepository;
        this.keyGenerator = keyGenerator;
        this.notificationService = notificationService;
        this.licenseSecurityService = licenseSecurityService;
        this.clock = clock;
    }

    /**
     * Retrieves confirmation details for Super Admin prior to key generation.
     */
    @Transactional(readOnly = true)
    public LicenseKeyConfirmationDto getConfirmationDetails(Long paymentRequestId) {
        LicensePaymentRequest req = paymentRequestRepository.findById(paymentRequestId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment request not found with ID: " + paymentRequestId));

        if (req.getPaymentRequestStatus() != PaymentRequestStatus.APPROVED) {
            throw new BusinessRuleViolationException("Cannot generate license key for unapproved payment request. Status: " + req.getPaymentRequestStatus());
        }

        Tenant tenant = tenantRepository.findById(req.getTenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found: " + req.getTenantId()));

        return LicenseKeyConfirmationDto.builder()
                .shopName(tenant.getName())
                .tenantId(tenant.getId())
                .paymentRequestId(req.getId())
                .verifiedPaymentAmount(req.getVerifiedAmount() != null ? req.getVerifiedAmount() : req.getAmount())
                .planCode(req.getRequestedPlan().getPlanCode())
                .planName(req.getRequestedPlan().getPlanName())
                .validityMonths(12)
                .activationDeadlineDays(ACTIVATION_DEADLINE_DAYS)
                .build();
    }

    /**
     * Generates a cryptographically secure license key (Super Admin only).
     * Strictly idempotent; displays plaintext rawKey only once.
     */
    @Transactional
    public GeneratedLicenseKeyResponseDto generateLicenseKey(GenerateLicenseKeyRequestDto dto, String adminUsername) {
        Instant now = clock.instant();

        // 1. Idempotency Check
        if (dto.getIdempotencyKey() != null && !dto.getIdempotencyKey().isBlank()) {
            Optional<LicenseKey> existing = licenseKeyRepository.findByIdempotencyKey(dto.getIdempotencyKey().trim());
            if (existing.isPresent()) {
                log.info("Idempotent hit for key generation with idempotencyKey='{}'", dto.getIdempotencyKey());
                LicenseKey key = existing.get();
                Tenant t = tenantRepository.findById(key.getTenantId()).orElse(null);
                return GeneratedLicenseKeyResponseDto.builder()
                        .id(key.getId())
                        .tenantId(key.getTenantId())
                        .shopName(t != null ? t.getName() : key.getTenantId())
                        .planCode(LicenseService.DEFAULT_PLAN_CODE)
                        .amount(key.getPaymentRequest() != null ? key.getPaymentRequest().getAmount() : BigDecimal.ZERO)
                        .rawKey(null) // Do not re-expose plaintext on idempotent repeat
                        .keyMask(key.getKeyMask())
                        .status(key.getKeyStatus().name())
                        .expiresAt(key.getExpiresAt())
                        .validityMonths(12)
                        .generatedAt(key.getCreatedAt())
                        .build();
            }
        }

        // 2. Validate Payment Request
        LicensePaymentRequest req = paymentRequestRepository.findById(dto.getPaymentRequestId())
                .orElseThrow(() -> new ResourceNotFoundException("Payment request not found with ID: " + dto.getPaymentRequestId()));

        if (req.getPaymentRequestStatus() != PaymentRequestStatus.APPROVED) {
            throw new BusinessRuleViolationException("Payment request must be in APPROVED status to generate a license key.");
        }

        String tenantId = req.getTenantId();
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found: " + tenantId));

        // 3. Single Pending Key Rule
        Optional<LicenseKey> pendingKey = licenseKeyRepository.findPendingKeyByTenantId(tenantId);
        if (pendingKey.isPresent()) {
            LicenseKey existingPending = pendingKey.get();
            if (existingPending.getExpiresAt() != null && existingPending.getExpiresAt().isBefore(now)) {
                // Auto-expire obsolete pending key
                existingPending.setKeyStatus(LicenseKeyStatus.EXPIRED);
                licenseKeyRepository.save(existingPending);
            } else {
                throw new BusinessRuleViolationException(
                        "Tenant '" + tenantId + "' already has a pending license key (" + existingPending.getKeyMask() +
                        ") awaiting activation. Please activate it or regenerate with a reason.");
            }
        }

        // 4. Generate Key
        LicenseKeyGenerator.GeneratedKey generated = keyGenerator.generateKey();
        Instant expiresAt = now.plus(ACTIVATION_DEADLINE_DAYS, ChronoUnit.DAYS);

        LicenseKey licenseKey = LicenseKey.builder()
                .tenantId(tenantId)
                .paymentRequestId(req.getId())
                .keyHash(generated.keyHash())
                .keyPrefix(generated.keyPrefix())
                .keyMask(generated.keyMask())
                .idempotencyKey(dto.getIdempotencyKey() != null ? dto.getIdempotencyKey().trim() : null)
                .keyStatus(LicenseKeyStatus.GENERATED)
                .generatedBy(adminUsername)
                .expiresAt(expiresAt)
                .build();

        licenseKey = licenseKeyRepository.save(licenseKey);

        // 5. Audit Log
        auditLogRepository.save(LicenseAuditLog.builder()
                .tenantId(tenantId)
                .licenseId(req.getTenantLicenseId())
                .action(LicenseAction.LICENSE_KEY_GENERATED)
                .previousStatus(null)
                .newStatus(LicenseKeyStatus.GENERATED.name())
                .performedBy(adminUsername)
                .details("Generated yearly license key with mask " + generated.keyMask() + " linked to payment request #" + req.getId() + ". Activation deadline: " + expiresAt)
                .build());

        // 6. Notify Shop Owner
        notificationService.createDashboardNotification(
                tenantId,
                "LICENSE_KEY_GENERATED",
                "License Key Generated",
                "Your payment of INR " + req.getAmount() + " was verified and your annual license key (" +
                generated.keyMask() + ") has been generated. Please activate it within 30 days."
        );

        log.info("License key generated for tenant '{}' by Super Admin '{}' with mask '{}'", tenantId, adminUsername, generated.keyMask());

        return GeneratedLicenseKeyResponseDto.builder()
                .id(licenseKey.getId())
                .tenantId(tenantId)
                .shopName(tenant.getName())
                .planCode(req.getRequestedPlan().getPlanCode())
                .amount(req.getAmount())
                .rawKey(generated.rawKey())
                .keyMask(generated.keyMask())
                .status(licenseKey.getKeyStatus().name())
                .expiresAt(expiresAt)
                .validityMonths(12)
                .generatedAt(licenseKey.getCreatedAt())
                .build();
    }

    /**
     * Directly issues a shop-bound license key (Super Admin only) without requiring a prior payment request.
     * Displays plaintext rawKey only once.
     */
    @Transactional
    public GeneratedLicenseKeyResponseDto issueDirectLicenseKey(DirectIssueLicenseKeyRequestDto dto, String adminUsername) {
        Instant now = clock.instant();
        String tenantId = dto.getTenantId().trim();
        int validityMonths = dto.getValidityMonths() != null ? dto.getValidityMonths() : 12;

        if (dto.getIdempotencyKey() != null && !dto.getIdempotencyKey().isBlank()) {
            Optional<LicenseKey> existing = licenseKeyRepository.findByIdempotencyKey(dto.getIdempotencyKey().trim());
            if (existing.isPresent()) {
                LicenseKey key = existing.get();
                Tenant t = tenantRepository.findById(key.getTenantId()).orElse(null);
                return GeneratedLicenseKeyResponseDto.builder()
                        .id(key.getId())
                        .tenantId(key.getTenantId())
                        .shopName(t != null ? t.getName() : key.getTenantId())
                        .planCode(LicenseService.DEFAULT_PLAN_CODE)
                        .amount(BigDecimal.ZERO)
                        .rawKey(null)
                        .keyMask(key.getKeyMask())
                        .status(key.getKeyStatus().name())
                        .expiresAt(key.getExpiresAt())
                        .validityMonths(validityMonths)
                        .generatedAt(key.getCreatedAt())
                        .build();
            }
        }

        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found: " + tenantId));

        Optional<LicenseKey> pendingKey = licenseKeyRepository.findPendingKeyByTenantId(tenantId);
        if (pendingKey.isPresent()) {
            LicenseKey existingPending = pendingKey.get();
            if (existingPending.getExpiresAt() != null && existingPending.getExpiresAt().isBefore(now)) {
                existingPending.setKeyStatus(LicenseKeyStatus.EXPIRED);
                licenseKeyRepository.save(existingPending);
            } else {
                throw new BusinessRuleViolationException(
                        "Tenant '" + tenantId + "' already has a pending license key (" + existingPending.getKeyMask() +
                        ") awaiting activation. Please activate it or regenerate with a reason.");
            }
        }

        LicenseKeyGenerator.GeneratedKey generated = keyGenerator.generateKey();
        Instant expiresAt = now.plus(ACTIVATION_DEADLINE_DAYS, ChronoUnit.DAYS);

        LicenseKey licenseKey = LicenseKey.builder()
                .tenantId(tenantId)
                .paymentRequestId(null)
                .keyHash(generated.keyHash())
                .keyPrefix(generated.keyPrefix())
                .keyMask(generated.keyMask())
                .idempotencyKey(dto.getIdempotencyKey() != null ? dto.getIdempotencyKey().trim() : null)
                .keyStatus(LicenseKeyStatus.GENERATED)
                .generatedBy(adminUsername)
                .expiresAt(expiresAt)
                .build();

        licenseKey = licenseKeyRepository.save(licenseKey);

        String note = dto.getReferenceNote() != null && !dto.getReferenceNote().isBlank()
                ? " Reference: " + dto.getReferenceNote().trim()
                : "";
        auditLogRepository.save(LicenseAuditLog.builder()
                .tenantId(tenantId)
                .licenseId(null)
                .action(LicenseAction.LICENSE_KEY_GENERATED)
                .previousStatus(null)
                .newStatus(LicenseKeyStatus.GENERATED.name())
                .performedBy(adminUsername)
                .details("Directly issued " + validityMonths + "-month license key (" + generated.keyMask() + ")." + note)
                .build());

        notificationService.createDashboardNotification(
                tenantId,
                "LICENSE_KEY_GENERATED",
                "License Key Issued",
                "A " + validityMonths + "-month license key (" + generated.keyMask() + ") has been issued for your shop. Activate it within 30 days."
        );

        return GeneratedLicenseKeyResponseDto.builder()
                .id(licenseKey.getId())
                .tenantId(tenantId)
                .shopName(tenant.getName())
                .planCode(LicenseService.DEFAULT_PLAN_CODE)
                .amount(BigDecimal.ZERO)
                .rawKey(generated.rawKey())
                .keyMask(generated.keyMask())
                .status(licenseKey.getKeyStatus().name())
                .expiresAt(expiresAt)
                .validityMonths(validityMonths)
                .generatedAt(licenseKey.getCreatedAt())
                .build();
    }

    /**
     * Regenerates an expired or invalidated key with a mandatory reason.
     */
    @Transactional
    public GeneratedLicenseKeyResponseDto regenerateLicenseKey(Long oldKeyId, RegenerateLicenseKeyRequestDto dto, String adminUsername) {
        if (dto.getReason() == null || dto.getReason().trim().isBlank()) {
            throw new BusinessRuleViolationException("Regeneration reason is mandatory.");
        }

        LicenseKey oldKey = licenseKeyRepository.findById(oldKeyId)
                .orElseThrow(() -> new ResourceNotFoundException("License key not found with ID: " + oldKeyId));

        if (oldKey.getKeyStatus() == LicenseKeyStatus.ACTIVATED) {
            throw new BusinessRuleViolationException("Cannot regenerate an already ACTIVATED license key. A new payment and renewal is required.");
        }

        String tenantId = oldKey.getTenantId();
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found: " + tenantId));

        Instant now = clock.instant();

        // Mark old key INVALIDATED
        oldKey.setKeyStatus(LicenseKeyStatus.INVALIDATED);
        licenseKeyRepository.saveAndFlush(oldKey);

        // Generate new key
        LicenseKeyGenerator.GeneratedKey generated = keyGenerator.generateKey();
        Instant expiresAt = now.plus(ACTIVATION_DEADLINE_DAYS, ChronoUnit.DAYS);

        LicenseKey newKey = LicenseKey.builder()
                .tenantId(tenantId)
                .paymentRequestId(oldKey.getPaymentRequestId())
                .keyHash(generated.keyHash())
                .keyPrefix(generated.keyPrefix())
                .keyMask(generated.keyMask())
                .idempotencyKey(dto.getIdempotencyKey() != null ? dto.getIdempotencyKey().trim() : null)
                .keyStatus(LicenseKeyStatus.GENERATED)
                .generatedBy(adminUsername)
                .expiresAt(expiresAt)
                .build();

        newKey = licenseKeyRepository.save(newKey);

        // Record immutable regeneration history
        regenerationRepository.save(LicenseKeyRegeneration.builder()
                .tenantId(tenantId)
                .oldLicenseKeyId(oldKey.getId())
                .newLicenseKeyId(newKey.getId())
                .oldKeyMask(oldKey.getKeyMask())
                .newKeyMask(generated.keyMask())
                .reason(dto.getReason().trim())
                .regeneratedBy(adminUsername)
                .build());

        // Audit Log
        auditLogRepository.save(LicenseAuditLog.builder()
                .tenantId(tenantId)
                .licenseId(oldKey.getTenantLicenseId())
                .action(LicenseAction.LICENSE_KEY_REGENERATED)
                .previousStatus(oldKey.getKeyStatus().name())
                .newStatus(LicenseKeyStatus.GENERATED.name())
                .performedBy(adminUsername)
                .details("Regenerated key: " + oldKey.getKeyMask() + " -> " + generated.keyMask() + ". Reason: " + dto.getReason().trim())
                .build());

        // Notify Shop Owner
        notificationService.createDashboardNotification(
                tenantId,
                "LICENSE_KEY_REGENERATED",
                "License Key Regenerated",
                "Your license key was regenerated by platform administrator. New key (" + generated.keyMask() +
                ") is ready for activation within 30 days."
        );

        log.info("Regenerated license key for tenant '{}' by '{}': old='{}', new='{}'", tenantId, adminUsername, oldKey.getKeyMask(), generated.keyMask());

        return GeneratedLicenseKeyResponseDto.builder()
                .id(newKey.getId())
                .tenantId(tenantId)
                .shopName(tenant.getName())
                .planCode(LicenseService.DEFAULT_PLAN_CODE)
                .amount(oldKey.getPaymentRequest() != null ? oldKey.getPaymentRequest().getAmount() : BigDecimal.ZERO)
                .rawKey(generated.rawKey())
                .keyMask(generated.keyMask())
                .status(newKey.getKeyStatus().name())
                .expiresAt(expiresAt)
                .validityMonths(12)
                .generatedAt(newKey.getCreatedAt())
                .build();
    }

    /**
     * Activates a license key (Shop Owner only).
     * Online activation, atomic replacement, calendar-month arithmetic in Asia/Kolkata.
     */
    @Transactional
    public ActivationSuccessResponseDto activateLicenseKey(
            String tenantId,
            ActivateLicenseKeyRequestDto dto,
            String clientIp,
            String username
    ) {
        Instant now = clock.instant();

        // 1. Activation Lock & Brute-Force Check
        checkActivationLock(tenantId, clientIp, now);

        // 2. Normalize input key and compute SHA-256 hash
        String normalizedKey = keyGenerator.normalizeKey(dto.getLicenseKey());
        String keyHash = keyGenerator.hashKey(normalizedKey);

        // Atomic pessimistic write lock on license key to prevent concurrent activation races
        Optional<LicenseKey> keyOpt = licenseKeyRepository.findByKeyHashForUpdate(keyHash);

        // 3. Validate Key
        if (keyOpt.isEmpty() || !tenantId.equals(keyOpt.get().getTenantId())) {
            licenseSecurityService.recordFailedActivationAttempt(tenantId, clientIp, now, username);
            throw new BusinessRuleViolationException("Invalid or unacceptable license key. Please verify your key and try again.");
        }

        LicenseKey key = keyOpt.get();

        // Check if key was already activated (e.g. by another concurrent request)
        if (key.getKeyStatus() == LicenseKeyStatus.ACTIVATED) {
            throw new ResourceConflictException("License key has already been activated.");
        }

        boolean statusValid = (key.getKeyStatus() == LicenseKeyStatus.GENERATED || key.getKeyStatus() == LicenseKeyStatus.ASSIGNED);
        boolean notExpired = key.getExpiresAt() == null || now.isBefore(key.getExpiresAt());

        if (!statusValid || !notExpired) {
            licenseSecurityService.recordFailedActivationAttempt(tenantId, clientIp, now, username);
            throw new BusinessRuleViolationException("Invalid or unacceptable license key. Please verify your key and try again.");
        }

        // Record successful attempt
        attemptRepository.save(LicenseActivationAttempt.builder()
                .tenantId(tenantId)
                .ipAddress(clientIp)
                .success(true)
                .failureReason(null)
                .build());

        // 4. Atomic License Replacement
        TenantLicense license = tenantLicenseRepository.findByTenantId(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("No license record found for tenant: " + tenantId));

        LicenseStatus previousStatus = license.getLicenseStatus();

        // Calendar-month arithmetic in Asia/Kolkata (12 calendar months to 23:59:59 IST)
        // If the existing paid license is still active and paidExpiresAt is in the future,
        // calculate the new 12-month expiry from the existing paidExpiresAt (preserving remaining days).
        // If the license has already expired, calculate from the current time (now).
        Instant baseInstant = (license.getPaidExpiresAt() != null && license.getPaidExpiresAt().isAfter(now))
                ? license.getPaidExpiresAt()
                : now;

        Instant paidActivatedAt = now;
        Instant paidExpiresAt = calculateExpiryInstant(baseInstant, 12);
        Instant gracePeriodEndsAt = calculateGracePeriodEndInstant(baseInstant, 12, 3);

        license.setLicenseStatus(LicenseStatus.ACTIVE);
        license.setPaidActivatedAt(paidActivatedAt);
        license.setPaidExpiresAt(paidExpiresAt);
        license.setGracePeriodEndsAt(gracePeriodEndsAt);
        license.setActivatedBy(username);
        license = tenantLicenseRepository.save(license);

        // Update key status to ACTIVATED
        key.setKeyStatus(LicenseKeyStatus.ACTIVATED);
        key.setActivatedAt(now);
        key.setTenantLicenseId(license.getId());
        licenseKeyRepository.save(key);

        // Audit Log
        auditLogRepository.save(LicenseAuditLog.builder()
                .tenantId(tenantId)
                .licenseId(license.getId())
                .action(LicenseAction.LICENSE_ACTIVATED)
                .previousStatus(previousStatus.name())
                .newStatus(LicenseStatus.ACTIVE.name())
                .performedBy(username)
                .ipAddress(clientIp)
                .details("License successfully activated with key " + key.getKeyMask() + ". Paid validity: " + paidActivatedAt + " to " + paidExpiresAt)
                .build());

        // Notifications
        Tenant tenant = tenantRepository.findById(tenantId).orElse(null);
        String shopName = tenant != null ? tenant.getName() : tenantId;

        notificationService.createDashboardNotification(
                tenantId,
                "LICENSE_ACTIVATED",
                "License Activated Successfully",
                "Your annual license for " + shopName + " has been activated successfully! Valid until " + paidExpiresAt
        );

        notificationService.createEmailNotification(
                tenantId,
                "owner@" + tenantId + ".com",
                "LICENSE_ACTIVATED",
                "License Activated - " + shopName,
                String.format("Shop: %s\nPlan: YEARLY\nLicense ID: %d\nActivation Date: %s\nExpiry Date: %s\nStatus: ACTIVE\nMasked Key: %s\nValidity: 12 Calendar Months",
                        shopName, license.getId(), paidActivatedAt, paidExpiresAt, key.getKeyMask())
        );

        log.info("License activated for tenant '{}' with key '{}', expires at {}", tenantId, key.getKeyMask(), paidExpiresAt);

        return ActivationSuccessResponseDto.builder()
                .licenseId(license.getId())
                .tenantId(tenantId)
                .licensePlan(license.getLicensePlan() != null ? license.getLicensePlan().getPlanName() : "Yearly Plan")
                .activationDate(paidActivatedAt)
                .expiryDate(paidExpiresAt)
                .licenseStatus(LicenseStatus.ACTIVE.name())
                .maskedLicenseKey(key.getKeyMask())
                .build();
    }

    /**
     * Checks if tenant or IP is locked out due to excessive failed attempts.
     */
    private void checkActivationLock(String tenantId, String clientIp, Instant now) {
        List<LicenseActivationLock> tenantLocks = lockRepository.findActiveLocksByTenant(tenantId, now);
        if (!tenantLocks.isEmpty()) {
            throw new com.footwear.saas.common.exception.ActivationLockoutException(
                    "Too many failed activation attempts. License activation is temporarily locked for your store for 30 minutes. Please try again later or contact Super Admin.");
        }

        List<LicenseActivationLock> ipLocks = lockRepository.findActiveLocksByIp(clientIp, now);
        if (!ipLocks.isEmpty()) {
            throw new com.footwear.saas.common.exception.ActivationLockoutException(
                    "Too many failed activation attempts. License activation is temporarily locked from your IP address for 30 minutes. Please try again later or contact Super Admin.");
        }
    }

    /**
     * Handles failed activation attempts, incrementing counters and locking if threshold exceeded.
     */
    private void handleFailedActivationAttempt(String tenantId, String clientIp, Instant now, String username) {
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

        // Alert on 3 fails
        if (tenantFails == ALERT_FAILED_ATTEMPTS || ipFails == ALERT_FAILED_ATTEMPTS) {
            notificationService.createDashboardNotification(
                    "platform",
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

        // Lock on 5 fails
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
                    "platform",
                    "ACTIVATION_LOCKED",
                    "Activation Locked: " + tenantId,
                    "Tenant '" + tenantId + "' (IP: " + clientIp + ") has been locked out for 30 minutes due to 5 failed activation attempts."
            );
        }
    }

    /**
     * Super Admin manual unlock with mandatory reason.
     */
    @Transactional
    public void unlockActivation(Long lockId, UnlockActivationRequestDto dto, String adminUsername) {
        if (dto.getReason() == null || dto.getReason().trim().isBlank()) {
            throw new BusinessRuleViolationException("Unlock reason is mandatory.");
        }

        LicenseActivationLock lock = lockRepository.findById(lockId)
                .orElseThrow(() -> new ResourceNotFoundException("Activation lock record not found: " + lockId));

        Instant now = clock.instant();
        lock.setIsActive(false);
        lock.setUnlockedAt(now);
        lock.setUnlockedBy(adminUsername);
        lock.setUnlockReason(dto.getReason().trim());
        lockRepository.save(lock);

        auditLogRepository.save(LicenseAuditLog.builder()
                .tenantId(lock.getTenantId())
                .action(LicenseAction.ACTIVATION_UNLOCKED)
                .performedBy(adminUsername)
                .details("Manual activation unlock by Super Admin. Reason: " + dto.getReason().trim())
                .build());

        log.info("Activation lock #{} for tenant '{}' manually unlocked by '{}'", lockId, lock.getTenantId(), adminUsername);
    }

    /**
     * Lists active locks for Super Admin monitoring dashboard.
     */
    @Transactional(readOnly = true)
    public List<ActivationLockDto> listActiveLocks() {
        return lockRepository.findByIsActiveTrue().stream()
                .map(l -> {
                    Tenant t = tenantRepository.findById(l.getTenantId()).orElse(null);
                    return ActivationLockDto.builder()
                            .id(l.getId())
                            .tenantId(l.getTenantId())
                            .shopName(t != null ? t.getName() : l.getTenantId())
                            .lockedIp(l.getIpAddress())
                            .failedAttempts(l.getFailedAttempts())
                            .lockStartTime(l.getLockedAt())
                            .unlockTime(l.getLockedUntil())
                            .isActive(l.getIsActive())
                            .unlockedBy(l.getUnlockedBy())
                            .unlockReason(l.getUnlockReason())
                            .build();
                })
                .toList();
    }

    /**
     * Calculates 12-calendar-month expiry instant ending at 23:59:59 Asia/Kolkata.
     */
    public static Instant calculateExpiryInstant(Instant activationInstant, int durationMonths) {
        ZonedDateTime activationZdt = activationInstant.atZone(IST_ZONE);
        LocalDate activationDate = activationZdt.toLocalDate();
        LocalDate expiryDate = activationDate.plusMonths(durationMonths);
        LocalTime endOfDay = LocalTime.of(23, 59, 59);
        return ZonedDateTime.of(expiryDate, endOfDay, IST_ZONE).toInstant();
    }

    /**
     * Calculates grace period end instant (3 calendar days after expiry).
     */
    public static Instant calculateGracePeriodEndInstant(Instant activationInstant, int durationMonths, int graceDays) {
        ZonedDateTime activationZdt = activationInstant.atZone(IST_ZONE);
        LocalDate activationDate = activationZdt.toLocalDate();
        LocalDate expiryDate = activationDate.plusMonths(durationMonths);
        LocalDate graceEndDate = expiryDate.plusDays(graceDays);
        LocalTime endOfDay = LocalTime.of(23, 59, 59);
        return ZonedDateTime.of(graceEndDate, endOfDay, IST_ZONE).toInstant();
    }
}
