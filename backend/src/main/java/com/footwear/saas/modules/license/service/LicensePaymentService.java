package com.footwear.saas.modules.license.service;

import com.footwear.saas.common.exception.BusinessRuleViolationException;
import com.footwear.saas.common.exception.ResourceNotFoundException;
import com.footwear.saas.modules.license.dto.*;
import com.footwear.saas.modules.license.entity.*;
import com.footwear.saas.modules.license.repository.*;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

@Service
public class LicensePaymentService {

    private static final Logger log = LoggerFactory.getLogger(LicensePaymentService.class);

    private static final long MAX_SCREENSHOT_SIZE = 5 * 1024 * 1024; // 5 MB
    private static final Set<String> ALLOWED_IMAGE_TYPES = Set.of("image/jpeg", "image/png", "image/webp");

    private final Path uploadDir;
    private final PlatformPaymentConfigRepository platformPaymentConfigRepository;
    private final LicensePaymentRequestRepository licensePaymentRequestRepository;
    private final LicensePaymentTransactionRepository licensePaymentTransactionRepository;
    private final PaymentUtrRegistryRepository paymentUtrRegistryRepository;
    private final LicensePlanRepository licensePlanRepository;
    private final TenantLicenseRepository tenantLicenseRepository;
    private final TenantRepository tenantRepository;
    private final LicenseAuditLogRepository licenseAuditLogRepository;
    private final Clock clock;

    public LicensePaymentService(
            PlatformPaymentConfigRepository platformPaymentConfigRepository,
            LicensePaymentRequestRepository licensePaymentRequestRepository,
            LicensePaymentTransactionRepository licensePaymentTransactionRepository,
            PaymentUtrRegistryRepository paymentUtrRegistryRepository,
            LicensePlanRepository licensePlanRepository,
            TenantLicenseRepository tenantLicenseRepository,
            TenantRepository tenantRepository,
            LicenseAuditLogRepository licenseAuditLogRepository,
            Clock clock,
            @Value("${app.license.payment-screenshots-dir:uploads/payment-screenshots}") String uploadDirProperty
    ) {
        this.platformPaymentConfigRepository = platformPaymentConfigRepository;
        this.licensePaymentRequestRepository = licensePaymentRequestRepository;
        this.licensePaymentTransactionRepository = licensePaymentTransactionRepository;
        this.paymentUtrRegistryRepository = paymentUtrRegistryRepository;
        this.licensePlanRepository = licensePlanRepository;
        this.tenantLicenseRepository = tenantLicenseRepository;
        this.tenantRepository = tenantRepository;
        this.licenseAuditLogRepository = licenseAuditLogRepository;
        this.clock = clock;
        this.uploadDir = Paths.get(uploadDirProperty).toAbsolutePath().normalize();
    }

    @PostConstruct
    public void init() {
        try {
            if (!Files.exists(uploadDir)) {
                Files.createDirectories(uploadDir);
                log.info("Initialized payment screenshots directory: {}", uploadDir);
            }
        } catch (IOException e) {
            log.error("Could not create screenshot upload directory: {}", uploadDir, e);
        }
    }

    // =========================================================================
    // 1. PLATFORM PAYMENT CONFIGURATION (SUPER ADMIN & INSTRUCTIONS)
    // =========================================================================

    @Transactional(readOnly = true)
    public PaymentInstructionsDto getPaymentInstructions(String tenantId) {
        PlatformPaymentConfig config = platformPaymentConfigRepository.findFirstByIsActiveTrueOrderByIdDesc()
                .orElse(null);

        LicensePlan plan = licensePlanRepository.findByPlanCode("YEARLY").orElse(null);
        TenantLicense license = tenantId != null ? tenantLicenseRepository.findByTenantId(tenantId).orElse(null) : null;

        BigDecimal yearlyPrice = plan != null ? plan.getPrice() : null;
        boolean canSubmit = config != null && Boolean.TRUE.equals(config.getIsActive())
                && plan != null && Boolean.TRUE.equals(plan.getIsActive())
                && yearlyPrice != null && yearlyPrice.compareTo(BigDecimal.ZERO) > 0;

        String statusMessage;
        if (config == null || !Boolean.TRUE.equals(config.getIsActive())) {
            statusMessage = "Platform payment configuration is currently inactive. Please contact support.";
        } else if (plan == null || !Boolean.TRUE.equals(plan.getIsActive()) || yearlyPrice == null || yearlyPrice.compareTo(BigDecimal.ZERO) <= 0) {
            statusMessage = "Yearly subscription price is currently not configured by platform administrator. Please contact support.";
        } else if (license != null && (license.getLicenseStatus() == LicenseStatus.SUSPENDED || license.getLicenseStatus() == LicenseStatus.REVOKED)) {
            canSubmit = false;
            statusMessage = "Shop license is " + license.getLicenseStatus() + ". Subscription payment submission is disabled. Please contact platform support.";
        } else {
            statusMessage = "Platform is ready to accept manual UPI / Bank payments.";
        }

        String currentStatus = license != null ? license.getLicenseStatus().name() : "NONE";
        Instant expiresAt = license != null
                ? (license.getPaidExpiresAt() != null ? license.getPaidExpiresAt() : license.getTrialExpiresAt())
                : null;

        return PaymentInstructionsDto.builder()
                .upiId(config != null ? config.getUpiId() : null)
                .accountHolderName(config != null ? config.getAccountHolderName() : null)
                .bankAccountNumber(config != null ? config.getBankAccountNumber() : null)
                .ifscCode(config != null ? config.getIfscCode() : null)
                .bankName(config != null ? config.getBankName() : null)
                .paymentInstructions(config != null ? config.getPaymentInstructions() : null)
                .currentLicenseStatus(currentStatus)
                .currentPlanCode(plan != null ? plan.getPlanCode() : "YEARLY")
                .yearlyPrice(yearlyPrice)
                .currency(plan != null ? plan.getCurrency() : "INR")
                .licenseExpiresAt(expiresAt)
                .canSubmitPayment(canSubmit)
                .statusMessage(statusMessage)
                .build();
    }

    @Deprecated
    @Transactional(readOnly = true)
    public PublicPaymentInstructionsDto getPublicPaymentInstructions(String tenantId) {
        PaymentInstructionsDto base = getPaymentInstructions(tenantId);
        PublicPaymentInstructionsDto dto = new PublicPaymentInstructionsDto();
        dto.setUpiId(base.getUpiId());
        dto.setAccountHolderName(base.getAccountHolderName());
        dto.setBankAccountNumber(base.getBankAccountNumber());
        dto.setIfscCode(base.getIfscCode());
        dto.setBankName(base.getBankName());
        dto.setPaymentInstructions(base.getPaymentInstructions());
        dto.setCurrentLicenseStatus(base.getCurrentLicenseStatus());
        dto.setCurrentPlanCode(base.getCurrentPlanCode());
        dto.setYearlyPrice(base.getYearlyPrice());
        dto.setCurrency(base.getCurrency());
        dto.setLicenseExpiresAt(base.getLicenseExpiresAt());
        dto.setCanSubmitPayment(base.isCanSubmitPayment());
        dto.setStatusMessage(base.getStatusMessage());
        return dto;
    }

    @Transactional(readOnly = true)
    public PlatformPaymentConfigDto getAdminPlatformPaymentConfig() {
        PlatformPaymentConfig config = platformPaymentConfigRepository.findFirstByIsActiveTrueOrderByIdDesc()
                .orElseGet(() -> PlatformPaymentConfig.builder()
                        .upiId("platform@upi")
                        .accountHolderName("Footwear SaaS Platform")
                        .bankAccountNumber("98765432101234")
                        .ifscCode("SBIN0001234")
                        .bankName("State Bank of India")
                        .paymentInstructions("Scan the QR code or transfer the exact annual plan amount via Google Pay, PhonePe, Paytm, or Bank Transfer.")
                        .isActive(true)
                        .build());

        LicensePlan plan = licensePlanRepository.findByPlanCode("YEARLY").orElse(null);

        return PlatformPaymentConfigDto.builder()
                .id(config.getId())
                .upiId(config.getUpiId())
                .accountHolderName(config.getAccountHolderName())
                .bankAccountNumber(config.getBankAccountNumber())
                .ifscCode(config.getIfscCode())
                .bankName(config.getBankName())
                .paymentInstructions(config.getPaymentInstructions())
                .isActive(config.getIsActive())
                .yearlyPlanPrice(plan != null ? plan.getPrice() : null)
                .updatedAt(config.getUpdatedAt() != null ? config.getUpdatedAt() : Instant.now(clock))
                .build();
    }

    @Transactional
    public PlatformPaymentConfigDto updatePlatformPaymentConfig(PlatformPaymentConfigDto dto, String performedBy) {
        PlatformPaymentConfig config = platformPaymentConfigRepository.findFirstByIsActiveTrueOrderByIdDesc()
                .orElseGet(PlatformPaymentConfig::new);

        config.setUpiId(dto.getUpiId().trim());
        config.setAccountHolderName(dto.getAccountHolderName().trim());
        config.setBankAccountNumber(StringUtils.hasText(dto.getBankAccountNumber()) ? dto.getBankAccountNumber().trim() : null);
        config.setIfscCode(StringUtils.hasText(dto.getIfscCode()) ? dto.getIfscCode().trim().toUpperCase() : null);
        config.setBankName(StringUtils.hasText(dto.getBankName()) ? dto.getBankName().trim() : null);
        config.setPaymentInstructions(dto.getPaymentInstructions());
        config.setIsActive(dto.getIsActive() != null ? dto.getIsActive() : true);

        PlatformPaymentConfig saved = platformPaymentConfigRepository.save(config);

        // Update Yearly Plan price if provided
        BigDecimal newPrice = dto.getYearlyPlanPrice();
        if (newPrice != null && newPrice.compareTo(BigDecimal.ZERO) > 0) {
            licensePlanRepository.findByPlanCode("YEARLY").ifPresent(plan -> {
                plan.setPrice(newPrice);
                licensePlanRepository.save(plan);
                log.info("Yearly license plan price updated to {} by {}", newPrice, performedBy);
            });
        }

        LicensePlan plan = licensePlanRepository.findByPlanCode("YEARLY").orElse(null);

        return PlatformPaymentConfigDto.builder()
                .id(saved.getId())
                .upiId(saved.getUpiId())
                .accountHolderName(saved.getAccountHolderName())
                .bankAccountNumber(saved.getBankAccountNumber())
                .ifscCode(saved.getIfscCode())
                .bankName(saved.getBankName())
                .paymentInstructions(saved.getPaymentInstructions())
                .isActive(saved.getIsActive())
                .yearlyPlanPrice(plan != null ? plan.getPrice() : null)
                .updatedAt(saved.getUpdatedAt())
                .build();
    }

    // =========================================================================
    // 2. SHOP OWNER PAYMENT SUBMISSION & RETRIEVAL
    // =========================================================================

    @Transactional
    public PaymentRequestDto submitPaymentRequest(
            String tenantId,
            CreatePaymentRequestDto dto,
            MultipartFile screenshot,
            String submittedBy
    ) {
        // 1. Verify tenant existence and tenant-level status
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found: " + tenantId));
        if ("SUSPENDED".equalsIgnoreCase(tenant.getStatus())) {
            throw new AccessDeniedException("Shop account is suspended. Protected operations are disabled.");
        }

        // 2. Verify tenant license exists and license-level status
        TenantLicense license = tenantLicenseRepository.findByTenantId(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant license record not found for tenant: " + tenantId));

        if (license.getLicenseStatus() == LicenseStatus.SUSPENDED || license.getLicenseStatus() == LicenseStatus.REVOKED) {
            throw new AccessDeniedException("Shop license is " + license.getLicenseStatus() + 
                    ". Subscription payment submission is disabled. Please contact platform support.");
        }

        // 2.5 Prevent multiple concurrent pending payment requests per tenant (ISS-LIC-05)
        if (licensePaymentRequestRepository.existsByTenantIdAndPaymentRequestStatus(tenantId, PaymentRequestStatus.PENDING)) {
            throw new BusinessRuleViolationException(
                    "A payment request for your store is currently under review. Please wait for Super Admin verification.");
        }

        // 3. Verify yearly plan and active pricing
        LicensePlan plan = licensePlanRepository.findByPlanCode("YEARLY")
                .orElseThrow(() -> new ResourceNotFoundException("Yearly license plan not found"));

        if (!Boolean.TRUE.equals(plan.getIsActive()) || plan.getPrice() == null || plan.getPrice().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalStateException("Yearly subscription price is currently not configured by platform administrator. Payment submission disabled.");
        }

        // 4. Validate amount
        if (dto.getAmount() == null || dto.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Payment amount must be greater than zero.");
        }
        if (dto.getAmount().compareTo(plan.getPrice()) != 0) {
            throw new IllegalArgumentException("Payment amount (" + dto.getAmount() + ") must match the active yearly plan price of " + plan.getPrice());
        }

        // 5. Validate payment date
        LocalDate today = LocalDate.now(clock);
        if (dto.getPaymentDate() == null || dto.getPaymentDate().isAfter(today)) {
            throw new IllegalArgumentException("Payment date cannot be in the future.");
        }

        // 6. Validate transaction reference uniqueness via Centralized Registry (case-insensitive & trimmed)
        String cleanRef = dto.getTransactionReference().trim().toUpperCase();
        if (cleanRef.length() < 6) {
            throw new IllegalArgumentException("Transaction reference must be at least 6 characters.");
        }
        Optional<PaymentUtrRegistry> regOpt = paymentUtrRegistryRepository.findByNormalizedUtr(cleanRef);
        if (regOpt.isPresent()) {
            if ("VERIFIED".equalsIgnoreCase(regOpt.get().getUtrStatus())) {
                throw new IllegalArgumentException("Transaction reference '" + cleanRef + "' has already been verified on the platform.");
            } else {
                throw new IllegalArgumentException("A payment request with transaction reference '" + cleanRef + "' already exists or is under review.");
            }
        }
        if (licensePaymentRequestRepository.existsByTransactionReferenceIgnoreCaseAndPaymentRequestStatusIn(
                cleanRef, List.of(PaymentRequestStatus.PENDING, PaymentRequestStatus.APPROVED))) {
            throw new IllegalArgumentException("A payment request with transaction reference '" + cleanRef + "' already exists or is under review.");
        }
        if (licensePaymentTransactionRepository.existsByTransactionReferenceIgnoreCase(cleanRef)) {
            throw new IllegalArgumentException("Transaction reference '" + cleanRef + "' has already been verified on the platform.");
        }

        // 7. Process optional screenshot securely
        String savedScreenshotPath = null;
        if (screenshot != null && !screenshot.isEmpty()) {
            savedScreenshotPath = storeScreenshotSecurely(screenshot, cleanRef);
        }

        // 8. Build and save LicensePaymentRequest with immutable plan price snapshot
        LicensePaymentRequest request = LicensePaymentRequest.builder()
                .tenantId(tenantId)
                .tenantLicenseId(license.getId())
                .requestedPlan(plan)
                .amount(dto.getAmount())
                .planPriceSnapshot(plan.getPrice())
                .currency(plan.getCurrency())
                .paymentMethod(StringUtils.hasText(dto.getPaymentMethod()) ? dto.getPaymentMethod().trim() : "UPI")
                .paymentApp(dto.getPaymentApp().trim().toUpperCase())
                .transactionReference(cleanRef)
                .paymentDate(dto.getPaymentDate())
                .screenshotPath(savedScreenshotPath)
                .remarks(StringUtils.hasText(dto.getRemarks()) ? dto.getRemarks().trim() : null)
                .paymentRequestStatus(PaymentRequestStatus.PENDING)
                .submittedAt(Instant.now(clock))
                .build();

        LicensePaymentRequest saved;
        try {
            saved = licensePaymentRequestRepository.saveAndFlush(request);
        } catch (DataIntegrityViolationException ex) {
            if (ex.getMessage() != null && ex.getMessage().contains("uk_license_payment_req_tenant_pending")) {
                throw new BusinessRuleViolationException(
                        "A payment request for your store is currently under review. Please wait for Super Admin verification.");
            }
            throw ex;
        }

        // 9. Record immutable audit log
        licenseAuditLogRepository.save(LicenseAuditLog.builder()
                .tenantId(tenantId)
                .licenseId(license.getId())
                .action(LicenseAction.PAYMENT_SUBMITTED)
                .performedBy(submittedBy)
                .details(String.format("Payment request submitted for %s %s (Ref: %s, App: %s)",
                        plan.getCurrency(), dto.getAmount(), cleanRef, dto.getPaymentApp()))
                .createdAt(Instant.now(clock))
                .build());

        log.info("Payment request #{} submitted by {} for tenant '{}' with ref '{}'",
                saved.getId(), submittedBy, tenantId, cleanRef);

        return mapToDto(saved, tenant.getName());
    }

    @Transactional(readOnly = true)
    public List<PaymentRequestDto> getMyPaymentRequests(String tenantId) {
        Tenant tenant = tenantRepository.findById(tenantId).orElse(null);
        String shopName = tenant != null ? tenant.getName() : tenantId;

        return licensePaymentRequestRepository.findByTenantIdOrderBySubmittedAtDesc(tenantId)
                .stream()
                .map(req -> mapToDto(req, shopName))
                .toList();
    }

    @Transactional(readOnly = true)
    public Resource getPaymentScreenshot(Long requestId, String callerTenantId, boolean isSuperAdmin) {
        LicensePaymentRequest request = licensePaymentRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment request not found: " + requestId));

        if (!isSuperAdmin && !request.getTenantId().equalsIgnoreCase(callerTenantId)) {
            throw new AccessDeniedException("Access denied: You cannot view screenshots belonging to another shop");
        }

        if (!StringUtils.hasText(request.getScreenshotPath())) {
            throw new ResourceNotFoundException("No screenshot uploaded for payment request: " + requestId);
        }

        Path file = Paths.get(request.getScreenshotPath()).normalize();
        if (!Files.exists(file) || !Files.isReadable(file)) {
            throw new ResourceNotFoundException("Screenshot file not found on disk");
        }

        return new FileSystemResource(file);
    }

    // =========================================================================
    // 3. SUPER ADMIN PAYMENT REVIEW & MANUAL VERIFICATION
    // =========================================================================

    @Transactional(readOnly = true)
    public Page<PaymentRequestDto> listAllPaymentRequests(
            PaymentRequestStatus status,
            String search,
            LocalDate fromDate,
            LocalDate toDate,
            Pageable pageable
    ) {
        Specification<LicensePaymentRequest> spec = (root, query, cb) -> {
            var predicates = new ArrayList<jakarta.persistence.criteria.Predicate>();

            if (status != null) {
                predicates.add(cb.equal(root.get("paymentRequestStatus"), status));
            }

            if (StringUtils.hasText(search)) {
                String searchLike = "%" + search.trim().toLowerCase() + "%";
                var tenantJoin = root.join("tenant", jakarta.persistence.criteria.JoinType.LEFT);
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("tenantId")), searchLike),
                        cb.like(cb.lower(root.get("transactionReference")), searchLike),
                        cb.like(cb.lower(tenantJoin.get("name")), searchLike)
                ));
            }

            if (fromDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("paymentDate"), fromDate));
            }

            if (toDate != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("paymentDate"), toDate));
            }

            return cb.and(predicates.toArray(new jakarta.persistence.criteria.Predicate[0]));
        };

        return licensePaymentRequestRepository.findAll(spec, pageable)
                .map(req -> mapToDto(req, req.getTenant() != null ? req.getTenant().getName() : req.getTenantId()));
    }

    @Transactional
    public PaymentRequestDto verifyPayment(Long requestId, VerifyPaymentRequestDto dto, String verifiedBy) {
        LicensePaymentRequest request = licensePaymentRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment request not found: " + requestId));

        if (request.getPaymentRequestStatus() == PaymentRequestStatus.APPROVED) {
            throw new IllegalStateException("Payment request has already been verified.");
        }
        if (request.getPaymentRequestStatus() != PaymentRequestStatus.PENDING) {
            throw new IllegalStateException("Payment request cannot be verified because current status is " + request.getPaymentRequestStatus());
        }

        if (dto == null) {
            throw new IllegalArgumentException("Verification details are required.");
        }

        // 1. Establish actual credited amount (manual bank comparison against immutable plan price snapshot)
        BigDecimal actualAmount = dto.getActualAmount();
        if (actualAmount == null || actualAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Actual credited amount is required and must be greater than zero.");
        }

        BigDecimal expectedPrice = request.getPlanPriceSnapshot();
        if (expectedPrice == null || expectedPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalStateException("Payment request has no valid plan price snapshot.");
        }

        if (actualAmount.compareTo(expectedPrice) != 0) {
            throw new IllegalArgumentException(String.format(
                    "Actual verified amount (%s) does not match the request's locked plan price snapshot of %s. " +
                    "If the payment received is partial or incorrect, reject the request with the reason.",
                    actualAmount, expectedPrice));
        }

        // 2. Establish actual transaction reference / UTR (normalized case-insensitively)
        if (!StringUtils.hasText(dto.getActualTransactionReference())) {
            throw new IllegalArgumentException("Actual transaction reference / UTR is required.");
        }
        String actualRef = dto.getActualTransactionReference().trim().toUpperCase();
        if (actualRef.length() < 6) {
            throw new IllegalArgumentException("Actual transaction reference must be at least 6 characters.");
        }

        // Check global Centralized Registry for conflict with other requests/transactions
        paymentUtrRegistryRepository.findByNormalizedUtr(actualRef).ifPresent(reg -> {
            if (reg.getPaymentRequestId() != null && !reg.getPaymentRequestId().equals(request.getId())) {
                throw new IllegalStateException("Transaction reference '" + actualRef + "' is already registered to another payment request (" + reg.getPaymentRequestId() + ").");
            }
            if ("VERIFIED".equalsIgnoreCase(reg.getUtrStatus()) && (reg.getPaymentRequestId() == null || !reg.getPaymentRequestId().equals(request.getId()))) {
                throw new IllegalStateException("Transaction reference '" + actualRef + "' has already been verified into a transaction record.");
            }
        });

        // Prevent duplicate transaction verification across ledger transactions
        if (licensePaymentTransactionRepository.existsByTransactionReferenceIgnoreCase(actualRef)) {
            throw new IllegalStateException("Transaction reference '" + actualRef + "' has already been verified into a transaction record.");
        }

        // Prevent collision with another shop's active/approved payment request
        boolean existsElsewhere = licensePaymentRequestRepository.findAllByTransactionReferenceIgnoreCase(actualRef)
                .stream()
                .anyMatch(r -> !r.getId().equals(request.getId()) &&
                        (r.getPaymentRequestStatus() == PaymentRequestStatus.PENDING || r.getPaymentRequestStatus() == PaymentRequestStatus.APPROVED));
        if (existsElsewhere) {
            throw new IllegalStateException("Actual transaction reference '" + actualRef + "' is already in use by another active or approved payment request.");
        }

        // 3. Establish actual bank payment date
        LocalDate actualDate = dto.getActualPaymentDate();
        if (actualDate == null) {
            throw new IllegalArgumentException("Actual payment date is required.");
        }
        LocalDate today = LocalDate.now(clock);
        if (actualDate.isAfter(today)) {
            throw new IllegalArgumentException("Actual payment date cannot be in the future.");
        }

        Instant now = Instant.now(clock);

        // 4. Update Request snapshot with actual verified data
        request.setPaymentRequestStatus(PaymentRequestStatus.APPROVED);
        request.setReviewedBy(verifiedBy);
        request.setReviewedAt(now);
        request.setVerifiedAmount(actualAmount);
        request.setVerifiedTransactionReference(actualRef);
        request.setVerificationNotes(dto.getNotes() != null ? dto.getNotes().trim() : null);
        LicensePaymentRequest savedRequest = licensePaymentRequestRepository.save(request);

        // 5. Create immutable permanent payment transaction ledger record
        LicensePaymentTransaction tx = LicensePaymentTransaction.builder()
                .tenantId(request.getTenantId())
                .licensePaymentRequestId(request.getId())
                .amount(actualAmount)
                .currency(request.getCurrency())
                .paymentMethod(request.getPaymentMethod())
                .transactionReference(actualRef)
                .paymentDate(actualDate)
                .verificationStatus("VERIFIED")
                .verifiedBy(verifiedBy)
                .verifiedAt(now)
                .notes(dto.getNotes() != null ? dto.getNotes().trim() : null)
                .build();

        licensePaymentTransactionRepository.save(tx);

        // 6. Record immutable audit log
        String notes = (StringUtils.hasText(dto.getNotes())) ? " Notes: " + dto.getNotes().trim() : "";
        licenseAuditLogRepository.save(LicenseAuditLog.builder()
                .tenantId(request.getTenantId())
                .licenseId(request.getTenantLicenseId())
                .action(LicenseAction.PAYMENT_APPROVED)
                .performedBy(verifiedBy)
                .details(String.format("Payment verified by %s: actual amount %s %s, actual UTR %s, bank credit date %s.%s",
                        verifiedBy, request.getCurrency(), actualAmount, actualRef, actualDate, notes))
                .createdAt(now)
                .build());

        // 7. Strict Separation: DO NOT activate license, DO NOT generate keys, DO NOT change expiry date
        log.info("Payment request #{} verified by Super Admin '{}' for tenant '{}' with actual UTR '{}' and amount {}",
                requestId, verifiedBy, request.getTenantId(), actualRef, actualAmount);

        return mapToDto(savedRequest, request.getTenant() != null ? request.getTenant().getName() : request.getTenantId());
    }

    @Transactional
    public PaymentRequestDto rejectPayment(Long requestId, RejectPaymentRequestDto dto, String rejectedBy) {
        LicensePaymentRequest request = licensePaymentRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment request not found: " + requestId));

        if (request.getPaymentRequestStatus() == PaymentRequestStatus.REJECTED) {
            throw new IllegalStateException("Payment request has already been rejected.");
        }
        if (request.getPaymentRequestStatus() != PaymentRequestStatus.PENDING) {
            throw new IllegalStateException("Payment request cannot be rejected because current status is " + request.getPaymentRequestStatus());
        }

        if (dto == null || !StringUtils.hasText(dto.getReason())) {
            throw new IllegalArgumentException("Rejection reason is required.");
        }

        Instant now = Instant.now(clock);

        request.setPaymentRequestStatus(PaymentRequestStatus.REJECTED);
        request.setReviewedBy(rejectedBy);
        request.setReviewedAt(now);
        request.setRejectionReason(dto.getReason().trim());
        LicensePaymentRequest savedRequest = licensePaymentRequestRepository.save(request);

        // Record immutable audit log
        licenseAuditLogRepository.save(LicenseAuditLog.builder()
                .tenantId(request.getTenantId())
                .licenseId(request.getTenantLicenseId())
                .action(LicenseAction.PAYMENT_REJECTED)
                .performedBy(rejectedBy)
                .details(String.format("Payment rejected by %s for %s %s (Ref: %s). Reason: %s",
                        rejectedBy, request.getCurrency(), request.getAmount(), request.getTransactionReference(), dto.getReason().trim()))
                .createdAt(now)
                .build());

        log.info("Payment request #{} rejected by Super Admin '{}' for tenant '{}'. Reason: {}",
                requestId, rejectedBy, request.getTenantId(), dto.getReason().trim());

        return mapToDto(savedRequest, request.getTenant() != null ? request.getTenant().getName() : request.getTenantId());
    }

    // =========================================================================
    // 4. SECURE SCREENSHOT HANDLING HELPER
    // =========================================================================

    private String storeScreenshotSecurely(MultipartFile file, String txRef) {
        if (file.getSize() > MAX_SCREENSHOT_SIZE) {
            throw new IllegalArgumentException("Screenshot file exceeds maximum allowed size of 5 MB");
        }

        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_IMAGE_TYPES.contains(contentType.toLowerCase())) {
            throw new IllegalArgumentException("Invalid file format. Only JPEG, PNG, and WEBP images are supported");
        }

        try {
            byte[] bytes = file.getBytes();
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(bytes));
            if (img == null) {
                throw new IllegalArgumentException("The uploaded file is not a valid image");
            }

            String ext = switch (contentType.toLowerCase()) {
                case "image/jpeg" -> "jpg";
                case "image/webp" -> "webp";
                default -> "png";
            };

            String safeFileName = UUID.randomUUID() + "." + ext;
            Path destination = uploadDir.resolve(safeFileName).normalize();

            // Guard against path traversal
            if (!destination.startsWith(uploadDir)) {
                throw new SecurityException("Invalid path traversal detected in screenshot storage");
            }

            Files.copy(new ByteArrayInputStream(bytes), destination, StandardCopyOption.REPLACE_EXISTING);
            return destination.toString();
        } catch (IllegalArgumentException | SecurityException e) {
            throw e;
        } catch (Exception e) {
            log.error("Failed to store screenshot securely for transaction reference '{}': {}", txRef, e.getMessage(), e);
            throw new RuntimeException("Failed to store payment screenshot: " + e.getMessage(), e);
        }
    }

    private PaymentRequestDto mapToDto(LicensePaymentRequest req, String shopName) {
        boolean hasScreenshot = StringUtils.hasText(req.getScreenshotPath()) && Files.exists(Paths.get(req.getScreenshotPath()));
        String contentType = null;
        if (hasScreenshot) {
            String path = req.getScreenshotPath().toLowerCase();
            if (path.endsWith(".jpg") || path.endsWith(".jpeg")) contentType = "image/jpeg";
            else if (path.endsWith(".webp")) contentType = "image/webp";
            else contentType = "image/png";
        }

        return PaymentRequestDto.builder()
                .id(req.getId())
                .tenantId(req.getTenantId())
                .shopName(shopName)
                .tenantLicenseId(req.getTenantLicenseId())
                .requestedPlanId(req.getRequestedPlan() != null ? req.getRequestedPlan().getId() : null)
                .planCode(req.getRequestedPlan() != null ? req.getRequestedPlan().getPlanCode() : "YEARLY")
                .planName(req.getRequestedPlan() != null ? req.getRequestedPlan().getPlanName() : "Yearly License")
                .amount(req.getAmount())
                .planPriceSnapshot(req.getPlanPriceSnapshot())
                .currency(req.getCurrency())
                .paymentMethod(req.getPaymentMethod())
                .paymentApp(req.getPaymentApp())
                .transactionReference(req.getTransactionReference())
                .paymentDate(req.getPaymentDate())
                .paymentRequestStatus(req.getPaymentRequestStatus())
                .remarks(req.getRemarks())
                .hasScreenshot(hasScreenshot)
                .screenshotContentType(contentType)
                .submittedAt(req.getSubmittedAt())
                .reviewedBy(req.getReviewedBy())
                .reviewedAt(req.getReviewedAt())
                .rejectionReason(req.getRejectionReason())
                .verifiedAmount(req.getVerifiedAmount())
                .verifiedTransactionReference(req.getVerifiedTransactionReference())
                .verificationNotes(req.getVerificationNotes())
                .createdAt(req.getCreatedAt())
                .updatedAt(req.getUpdatedAt())
                .build();
    }
}
