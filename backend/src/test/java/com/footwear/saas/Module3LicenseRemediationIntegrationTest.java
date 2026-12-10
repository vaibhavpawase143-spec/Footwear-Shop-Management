package com.footwear.saas;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.footwear.saas.common.exception.ResourceConflictException;
import com.footwear.saas.modules.auth.entity.Role;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.RoleRepository;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.auth.security.AuthenticationRateLimiter;
import com.footwear.saas.modules.auth.security.JwtTokenProvider;
import com.footwear.saas.modules.license.dto.ActivateLicenseKeyRequestDto;
import com.footwear.saas.modules.license.dto.CreatePaymentRequestDto;
import com.footwear.saas.modules.license.dto.GenerateLicenseKeyRequestDto;
import com.footwear.saas.modules.license.dto.GeneratedLicenseKeyResponseDto;
import com.footwear.saas.modules.license.entity.*;
import com.footwear.saas.modules.license.repository.*;
import com.footwear.saas.modules.license.service.LicenseKeyGenerator;
import com.footwear.saas.modules.license.service.LicenseKeyManagementService;
import com.footwear.saas.modules.license.service.LicensePaymentService;
import com.footwear.saas.modules.license.service.LicenseService;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import com.footwear.saas.testutil.TestAuditCleanupHelper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public class Module3LicenseRemediationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private TenantLicenseRepository tenantLicenseRepository;

    @Autowired
    private LicensePlanRepository licensePlanRepository;

    @Autowired
    private LicensePaymentRequestRepository licensePaymentRequestRepository;

    @Autowired
    private LicensePaymentTransactionRepository licensePaymentTransactionRepository;

    @Autowired
    private LicenseKeyRepository licenseKeyRepository;

    @Autowired
    private LicenseAuditLogRepository licenseAuditLogRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private AuthenticationRateLimiter rateLimiter;

    @Autowired
    private TestAuditCleanupHelper testAuditCleanupHelper;

    @Autowired
    private LicenseKeyManagementService licenseKeyManagementService;

    @Autowired
    private LicenseKeyGenerator licenseKeyGenerator;

    @Autowired
    private LicenseService licenseService;

    @Autowired
    private LicensePaymentService licensePaymentService;

    private Tenant testTenant;
    private User shopOwner;
    private User superAdmin;
    private String ownerToken;
    private String adminToken;
    private LicensePlan yearlyPlan;

    private static final String TENANT_ID = "mod3-remed-shop";

    @BeforeEach
    void setUp() {
        rateLimiter.resetAll();
        testAuditCleanupHelper.deleteAllLicenseKeysAndSecurity();
        testAuditCleanupHelper.deleteAllPayments();
        testAuditCleanupHelper.deleteAllLicenseAuditLogs();
        tenantLicenseRepository.deleteAll();

        Role rOwner = roleRepository.findByName("ROLE_SHOP_OWNER")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_SHOP_OWNER").description("Shop Owner").build()));
        Role rAdmin = roleRepository.findByName("ROLE_SUPER_ADMIN")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_SUPER_ADMIN").description("Super Admin").build()));

        testTenant = tenantRepository.findById(TENANT_ID).orElseGet(() ->
                tenantRepository.save(Tenant.builder()
                        .id(TENANT_ID)
                        .name("Mod3 Remediation Shop")
                        .subdomain(TENANT_ID)
                        .currency("INR")
                        .timezone("Asia/Kolkata")
                        .status("ACTIVE")
                        .build())
        );

        shopOwner = userRepository.findByUsername("owner_mod3").orElseGet(() ->
                userRepository.save(User.builder()
                        .tenantId(TENANT_ID)
                        .username("owner_mod3")
                        .email("owner_mod3@test.com")
                        .passwordHash(passwordEncoder.encode("Password123!"))
                        .firstName("Owner")
                        .lastName("Mod3")
                        .emailVerified(true)
                        .isActive(true)
                        .roles(Set.of(rOwner))
                        .build())
        );

        superAdmin = userRepository.findByUsername("admin_mod3").orElseGet(() ->
                userRepository.save(User.builder()
                        .tenantId("platform")
                        .username("admin_mod3")
                        .email("admin_mod3@platform.com")
                        .passwordHash(passwordEncoder.encode("Password123!"))
                        .firstName("Admin")
                        .lastName("Mod3")
                        .emailVerified(true)
                        .isActive(true)
                        .roles(Set.of(rAdmin))
                        .build())
        );

        ownerToken = jwtTokenProvider.generateAccessToken(shopOwner);
        adminToken = jwtTokenProvider.generateAccessToken(superAdmin);

        yearlyPlan = licensePlanRepository.findByPlanCode("YEARLY")
                .orElseGet(() -> licensePlanRepository.save(LicensePlan.builder()
                        .planCode("YEARLY")
                        .planName("Yearly License")
                        .durationMonths(12)
                        .trialDays(7)
                        .gracePeriodDays(3)
                        .price(new BigDecimal("4999.00"))
                        .currency("INR")
                        .isActive(true)
                        .build()));

        if (yearlyPlan.getPrice() == null || yearlyPlan.getPrice().compareTo(BigDecimal.ZERO) <= 0) {
            yearlyPlan.setPrice(new BigDecimal("4999.00"));
            yearlyPlan = licensePlanRepository.save(yearlyPlan);
        }
    }

    private LicenseKey createApprovedKeyForTenant(String tid) {
        TenantLicense lic = tenantLicenseRepository.findByTenantId(tid).orElseGet(() ->
                tenantLicenseRepository.save(TenantLicense.builder()
                        .tenantId(tid)
                        .licensePlan(yearlyPlan)
                        .licenseStatus(LicenseStatus.TRIAL_ACTIVE)
                        .build())
        );

        LicensePaymentRequest pReq = licensePaymentRequestRepository.save(LicensePaymentRequest.builder()
                .tenantId(tid)
                .tenantLicenseId(lic.getId())
                .requestedPlan(yearlyPlan)
                .amount(new BigDecimal("4999.00"))
                .planPriceSnapshot(new BigDecimal("4999.00"))
                .currency("INR")
                .paymentMethod("UPI")
                .paymentApp("GOOGLE_PAY")
                .transactionReference("UTR-" + System.nanoTime())
                .paymentDate(LocalDate.now())
                .paymentRequestStatus(PaymentRequestStatus.APPROVED)
                .build());

        LicenseKeyGenerator.GeneratedKey gk = licenseKeyGenerator.generateKey();
        return licenseKeyRepository.save(LicenseKey.builder()
                .tenantId(tid)
                .paymentRequestId(pReq.getId())
                .keyHash(gk.keyHash())
                .keyPrefix(gk.keyPrefix())
                .keyMask(gk.keyMask())
                .keyStatus(LicenseKeyStatus.GENERATED)
                .generatedBy("admin_mod3")
                .expiresAt(Instant.now().plus(30, ChronoUnit.DAYS))
                .build());
    }

    // =========================================================================
    // FIX 1 – ISS-LIC-01: Renewal Expiry Arithmetic Tests
    // =========================================================================

    @Test
    @DisplayName("ISS-LIC-01: Renewal 25 days before expiry calculates new expiry from existing paidExpiresAt")
    void testRenewal25DaysBeforeExpiry_PreservesRemainingDays() {
        ZoneId ist = ZoneId.of("Asia/Kolkata");
        Instant now = Instant.now();
        // Suppose current paid license expires in 25 days
        LocalDate existingExpiryDate = now.atZone(ist).toLocalDate().plusDays(25);
        Instant existingPaidExpiresAt = ZonedDateTime.of(existingExpiryDate, LocalTime.of(23, 59, 59), ist).toInstant();

        TenantLicense lic = tenantLicenseRepository.save(TenantLicense.builder()
                .tenantId(TENANT_ID)
                .licensePlan(yearlyPlan)
                .licenseStatus(LicenseStatus.ACTIVE)
                .paidActivatedAt(now.minus(340, ChronoUnit.DAYS))
                .paidExpiresAt(existingPaidExpiresAt)
                .gracePeriodEndsAt(existingPaidExpiresAt.plus(3, ChronoUnit.DAYS))
                .build());

        LicenseKeyGenerator.GeneratedKey gk = licenseKeyGenerator.generateKey();
        licenseKeyRepository.save(LicenseKey.builder()
                .tenantId(TENANT_ID)
                .keyHash(gk.keyHash())
                .keyPrefix(gk.keyPrefix())
                .keyMask(gk.keyMask())
                .keyStatus(LicenseKeyStatus.GENERATED)
                .generatedBy("admin_mod3")
                .expiresAt(now.plus(30, ChronoUnit.DAYS))
                .build());

        ActivateLicenseKeyRequestDto dto = ActivateLicenseKeyRequestDto.builder()
                .licenseKey(gk.rawKey())
                .confirmation(true)
                .build();

        var res = licenseKeyManagementService.activateLicenseKey(TENANT_ID, dto, "127.0.0.1", "owner_mod3");

        // The expected expiry must be 12 calendar months AFTER existingPaidExpiresAt, NOT after now
        LocalDate expectedNewExpiryDate = existingExpiryDate.plusMonths(12);
        Instant expectedNewExpiry = ZonedDateTime.of(expectedNewExpiryDate, LocalTime.of(23, 59, 59), ist).toInstant();

        assertThat(res.getExpiryDate()).isEqualTo(expectedNewExpiry);

        TenantLicense updatedLic = tenantLicenseRepository.findByTenantId(TENANT_ID).orElseThrow();
        assertThat(updatedLic.getPaidExpiresAt()).isEqualTo(expectedNewExpiry);
        assertThat(updatedLic.getLicenseStatus()).isEqualTo(LicenseStatus.ACTIVE);
    }

    @Test
    @DisplayName("ISS-LIC-01: Renewal on the exact expiry date extends by 12 calendar months")
    void testRenewalOnExpiryDate_ExtendsBy12Months() {
        ZoneId ist = ZoneId.of("Asia/Kolkata");
        Instant now = Instant.now();
        LocalDate todayIst = now.atZone(ist).toLocalDate();
        Instant todayExpiry = ZonedDateTime.of(todayIst, LocalTime.of(23, 59, 59), ist).toInstant();

        TenantLicense lic = tenantLicenseRepository.save(TenantLicense.builder()
                .tenantId(TENANT_ID)
                .licensePlan(yearlyPlan)
                .licenseStatus(LicenseStatus.ACTIVE)
                .paidActivatedAt(now.minus(365, ChronoUnit.DAYS))
                .paidExpiresAt(todayExpiry)
                .gracePeriodEndsAt(todayExpiry.plus(3, ChronoUnit.DAYS))
                .build());

        LicenseKeyGenerator.GeneratedKey gk = licenseKeyGenerator.generateKey();
        licenseKeyRepository.save(LicenseKey.builder()
                .tenantId(TENANT_ID)
                .keyHash(gk.keyHash())
                .keyPrefix(gk.keyPrefix())
                .keyMask(gk.keyMask())
                .keyStatus(LicenseKeyStatus.GENERATED)
                .generatedBy("admin_mod3")
                .expiresAt(now.plus(30, ChronoUnit.DAYS))
                .build());

        ActivateLicenseKeyRequestDto dto = ActivateLicenseKeyRequestDto.builder()
                .licenseKey(gk.rawKey())
                .confirmation(true)
                .build();

        var res = licenseKeyManagementService.activateLicenseKey(TENANT_ID, dto, "127.0.0.1", "owner_mod3");

        LocalDate expectedDate = todayIst.plusMonths(12);
        Instant expectedExpiry = ZonedDateTime.of(expectedDate, LocalTime.of(23, 59, 59), ist).toInstant();
        assertThat(res.getExpiryDate()).isEqualTo(expectedExpiry);
    }

    @Test
    @DisplayName("ISS-LIC-01: Renewal after expiry calculates new expiry from current time (now)")
    void testRenewalAfterExpiry_CalculatesFromNow() {
        ZoneId ist = ZoneId.of("Asia/Kolkata");
        Instant now = Instant.now();
        LocalDate pastDate = now.atZone(ist).toLocalDate().minusDays(10);
        Instant expiredAt = ZonedDateTime.of(pastDate, LocalTime.of(23, 59, 59), ist).toInstant();

        tenantLicenseRepository.save(TenantLicense.builder()
                .tenantId(TENANT_ID)
                .licensePlan(yearlyPlan)
                .licenseStatus(LicenseStatus.EXPIRED)
                .paidActivatedAt(now.minus(400, ChronoUnit.DAYS))
                .paidExpiresAt(expiredAt)
                .gracePeriodEndsAt(expiredAt.plus(3, ChronoUnit.DAYS))
                .build());

        LicenseKeyGenerator.GeneratedKey gk = licenseKeyGenerator.generateKey();
        licenseKeyRepository.save(LicenseKey.builder()
                .tenantId(TENANT_ID)
                .keyHash(gk.keyHash())
                .keyPrefix(gk.keyPrefix())
                .keyMask(gk.keyMask())
                .keyStatus(LicenseKeyStatus.GENERATED)
                .generatedBy("admin_mod3")
                .expiresAt(now.plus(30, ChronoUnit.DAYS))
                .build());

        ActivateLicenseKeyRequestDto dto = ActivateLicenseKeyRequestDto.builder()
                .licenseKey(gk.rawKey())
                .confirmation(true)
                .build();

        var res = licenseKeyManagementService.activateLicenseKey(TENANT_ID, dto, "127.0.0.1", "owner_mod3");

        LocalDate todayIst = now.atZone(ist).toLocalDate();
        LocalDate expectedDate = todayIst.plusMonths(12);
        Instant expectedExpiry = ZonedDateTime.of(expectedDate, LocalTime.of(23, 59, 59), ist).toInstant();
        assertThat(res.getExpiryDate()).isEqualTo(expectedExpiry);
    }

    @Test
    @DisplayName("ISS-LIC-01: Multiple consecutive renewals cumulatively extend expiry by 12 months each")
    void testMultipleConsecutiveRenewals_ExtendsCumulatively() {
        ZoneId ist = ZoneId.of("Asia/Kolkata");
        Instant now = Instant.now();

        // Start with fresh trial
        tenantLicenseRepository.save(TenantLicense.builder()
                .tenantId(TENANT_ID)
                .licensePlan(yearlyPlan)
                .licenseStatus(LicenseStatus.TRIAL_ACTIVE)
                .trialStartedAt(now)
                .trialExpiresAt(now.plus(7, ChronoUnit.DAYS))
                .build());

        // Renewal 1: from trial to 12 months
        LicenseKeyGenerator.GeneratedKey k1 = licenseKeyGenerator.generateKey();
        licenseKeyRepository.save(LicenseKey.builder()
                .tenantId(TENANT_ID)
                .keyHash(k1.keyHash())
                .keyPrefix(k1.keyPrefix())
                .keyMask(k1.keyMask())
                .keyStatus(LicenseKeyStatus.GENERATED)
                .generatedBy("admin_mod3")
                .expiresAt(now.plus(30, ChronoUnit.DAYS))
                .build());

        var res1 = licenseKeyManagementService.activateLicenseKey(TENANT_ID,
                new ActivateLicenseKeyRequestDto(k1.rawKey(), true), "127.0.0.1", "owner_mod3");

        LocalDate todayIst = now.atZone(ist).toLocalDate();
        LocalDate year1ExpectedDate = todayIst.plusMonths(12);
        Instant year1Expiry = ZonedDateTime.of(year1ExpectedDate, LocalTime.of(23, 59, 59), ist).toInstant();
        assertThat(res1.getExpiryDate()).isEqualTo(year1Expiry);

        // Renewal 2: consecutive key activation while active
        LicenseKeyGenerator.GeneratedKey k2 = licenseKeyGenerator.generateKey();
        licenseKeyRepository.save(LicenseKey.builder()
                .tenantId(TENANT_ID)
                .keyHash(k2.keyHash())
                .keyPrefix(k2.keyPrefix())
                .keyMask(k2.keyMask())
                .keyStatus(LicenseKeyStatus.GENERATED)
                .generatedBy("admin_mod3")
                .expiresAt(now.plus(30, ChronoUnit.DAYS))
                .build());

        var res2 = licenseKeyManagementService.activateLicenseKey(TENANT_ID,
                new ActivateLicenseKeyRequestDto(k2.rawKey(), true), "127.0.0.1", "owner_mod3");

        LocalDate year2ExpectedDate = year1ExpectedDate.plusMonths(12);
        Instant year2Expiry = ZonedDateTime.of(year2ExpectedDate, LocalTime.of(23, 59, 59), ist).toInstant();
        assertThat(res2.getExpiryDate()).isEqualTo(year2Expiry);
    }

    @Test
    @DisplayName("ISS-LIC-01: Grace period activation sets new expiry from now and grace period 3 days after")
    void testGracePeriodRenewal_CalculatesFromNow() {
        ZoneId ist = ZoneId.of("Asia/Kolkata");
        Instant now = Instant.now();
        Instant expired2DaysAgo = now.minus(2, ChronoUnit.DAYS);

        tenantLicenseRepository.save(TenantLicense.builder()
                .tenantId(TENANT_ID)
                .licensePlan(yearlyPlan)
                .licenseStatus(LicenseStatus.GRACE_PERIOD)
                .paidActivatedAt(now.minus(367, ChronoUnit.DAYS))
                .paidExpiresAt(expired2DaysAgo)
                .gracePeriodEndsAt(now.plus(1, ChronoUnit.DAYS))
                .build());

        LicenseKeyGenerator.GeneratedKey gk = licenseKeyGenerator.generateKey();
        licenseKeyRepository.save(LicenseKey.builder()
                .tenantId(TENANT_ID)
                .keyHash(gk.keyHash())
                .keyPrefix(gk.keyPrefix())
                .keyMask(gk.keyMask())
                .keyStatus(LicenseKeyStatus.GENERATED)
                .generatedBy("admin_mod3")
                .expiresAt(now.plus(30, ChronoUnit.DAYS))
                .build());

        var res = licenseKeyManagementService.activateLicenseKey(TENANT_ID,
                new ActivateLicenseKeyRequestDto(gk.rawKey(), true), "127.0.0.1", "owner_mod3");

        LocalDate todayIst = now.atZone(ist).toLocalDate();
        LocalDate expectedExpiryDate = todayIst.plusMonths(12);
        Instant expectedExpiry = ZonedDateTime.of(expectedExpiryDate, LocalTime.of(23, 59, 59), ist).toInstant();
        LocalDate expectedGraceDate = expectedExpiryDate.plusDays(3);
        Instant expectedGrace = ZonedDateTime.of(expectedGraceDate, LocalTime.of(23, 59, 59), ist).toInstant();

        assertThat(res.getExpiryDate()).isEqualTo(expectedExpiry);
        TenantLicense updatedLic = tenantLicenseRepository.findByTenantId(TENANT_ID).orElseThrow();
        assertThat(updatedLic.getGracePeriodEndsAt()).isEqualTo(expectedGrace);
    }

    // =========================================================================
    // FIX 2 – ISS-LIC-02: Rate Limiting on Key Activation and Payments
    // =========================================================================

    @Test
    @DisplayName("ISS-LIC-02: Rate Limiting on POST /api/v1/license/activate blocks 6th attempt with HTTP 429")
    void testRateLimiting_LicenseActivate_BlocksSixthAttempt() throws Exception {
        ActivateLicenseKeyRequestDto dto = new ActivateLicenseKeyRequestDto("FSMS-TESTK-11111-22222-33333-44", true);

        // 5 requests pass to business logic (returning 400 for bad key)
        for (int i = 1; i <= 5; i++) {
            mockMvc.perform(post("/api/v1/license/activate")
                            .header("Authorization", "Bearer " + ownerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(dto)))
                    .andExpect(status().isBadRequest());
        }

        // 6th request is intercepted by filter with 429 Too Many Requests
        mockMvc.perform(post("/api/v1/license/activate")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.message").value("Too many failed activation attempts. Please try again later."));
    }

    @Test
    @DisplayName("ISS-LIC-02: Rate Limiting on POST /api/v1/license/payments/requests blocks 6th attempt with HTTP 429")
    void testRateLimiting_PaymentRequest_BlocksSixthAttempt() throws Exception {
        tenantLicenseRepository.save(TenantLicense.builder()
                .tenantId(TENANT_ID)
                .licensePlan(yearlyPlan)
                .licenseStatus(LicenseStatus.TRIAL_ACTIVE)
                .build());

        // 5 attempts with invalid UTR length 2 (failing at DTO validation with 400)
        for (int i = 1; i <= 5; i++) {
            CreatePaymentRequestDto dto = CreatePaymentRequestDto.builder()
                    .amount(new BigDecimal("4999.00"))
                    .transactionReference("U" + i) // short UTR
                    .paymentDate(LocalDate.now())
                    .paymentApp("GOOGLE_PAY")
                    .build();

            mockMvc.perform(post("/api/v1/license/payments/requests")
                            .header("Authorization", "Bearer " + ownerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(dto)))
                    .andExpect(status().isBadRequest());
        }

        // 6th attempt is blocked with 429 Too Many Requests
        CreatePaymentRequestDto dto6 = CreatePaymentRequestDto.builder()
                .amount(new BigDecimal("4999.00"))
                .transactionReference("UTR-TEST-666")
                .paymentDate(LocalDate.now())
                .paymentApp("GOOGLE_PAY")
                .build();

        mockMvc.perform(post("/api/v1/license/payments/requests")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto6)))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.message").value("Too many payment submission attempts. Please try again later."));
    }

    // =========================================================================
    // FIX 3 – ISS-LIC-03: Atomic License Activation Concurrency Test
    // =========================================================================

    @Test
    @DisplayName("ISS-LIC-03: Concurrent activation with same key allows exactly 1 success; 2nd gets 409 Conflict")
    void testConcurrentActivation_ExactlyOneSucceeds() throws Exception {
        tenantLicenseRepository.save(TenantLicense.builder()
                .tenantId(TENANT_ID)
                .licensePlan(yearlyPlan)
                .licenseStatus(LicenseStatus.TRIAL_ACTIVE)
                .build());

        LicenseKeyGenerator.GeneratedKey gk = licenseKeyGenerator.generateKey();
        licenseKeyRepository.save(LicenseKey.builder()
                .tenantId(TENANT_ID)
                .keyHash(gk.keyHash())
                .keyPrefix(gk.keyPrefix())
                .keyMask(gk.keyMask())
                .keyStatus(LicenseKeyStatus.GENERATED)
                .generatedBy("admin_mod3")
                .expiresAt(Instant.now().plus(30, ChronoUnit.DAYS))
                .build());

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(2);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger conflictCount = new AtomicInteger(0);

        for (int i = 0; i < 2; i++) {
            executor.submit(() -> {
                try {
                    startLatch.await();
                    ActivateLicenseKeyRequestDto dto = new ActivateLicenseKeyRequestDto(gk.rawKey(), true);
                    licenseKeyManagementService.activateLicenseKey(TENANT_ID, dto, "127.0.0.1", "owner_mod3");
                    successCount.incrementAndGet();
                } catch (ResourceConflictException e) {
                    conflictCount.incrementAndGet();
                } catch (Exception e) {
                    // other exceptions
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        boolean finished = doneLatch.await(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(finished).isTrue();
        assertThat(successCount.get()).isEqualTo(1);
        assertThat(conflictCount.get()).isEqualTo(1);

        LicenseKey keyAfter = licenseKeyRepository.findByKeyHash(gk.keyHash()).orElseThrow();
        assertThat(keyAfter.getKeyStatus()).isEqualTo(LicenseKeyStatus.ACTIVATED);

        TenantLicense licAfter = tenantLicenseRepository.findByTenantId(TENANT_ID).orElseThrow();
        assertThat(licAfter.getLicenseStatus()).isEqualTo(LicenseStatus.ACTIVE);
    }

    // =========================================================================
    // FIX 4 – ISS-LIC-04: UTR DTO Validation Tests
    // =========================================================================

    @Test
    @DisplayName("ISS-LIC-04: Transaction reference of 5 chars rejected by DTO validation; 6 chars accepted")
    void testUtrLengthValidation_Boundary() throws Exception {
        tenantLicenseRepository.save(TenantLicense.builder()
                .tenantId(TENANT_ID)
                .licensePlan(yearlyPlan)
                .licenseStatus(LicenseStatus.TRIAL_ACTIVE)
                .build());

        // 5 characters -> rejected with validation error
        CreatePaymentRequestDto dto5 = CreatePaymentRequestDto.builder()
                .amount(new BigDecimal("4999.00"))
                .transactionReference("UTR12")
                .paymentDate(LocalDate.now())
                .paymentApp("GOOGLE_PAY")
                .build();

        mockMvc.perform(post("/api/v1/license/payments/requests")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto5)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.data.transactionReference").value("Transaction reference must be between 6 and 100 characters"));

        // 6 characters -> accepted by DTO validation and created
        CreatePaymentRequestDto dto6 = CreatePaymentRequestDto.builder()
                .amount(new BigDecimal("4999.00"))
                .transactionReference("UTR123")
                .paymentDate(LocalDate.now())
                .paymentApp("GOOGLE_PAY")
                .build();

        mockMvc.perform(post("/api/v1/license/payments/requests")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto6)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.paymentRequestStatus").value("PENDING"));
    }

    // =========================================================================
    // FIX 5 – ISS-LIC-05: Duplicate Pending Payment Request Tests
    // =========================================================================

    @Test
    @DisplayName("ISS-LIC-05: Tenant cannot submit multiple simultaneous PENDING payment requests")
    void testDuplicatePendingPaymentRequest_Rejected() throws Exception {
        tenantLicenseRepository.save(TenantLicense.builder()
                .tenantId(TENANT_ID)
                .licensePlan(yearlyPlan)
                .licenseStatus(LicenseStatus.TRIAL_ACTIVE)
                .build());

        // 1. First payment request succeeds
        CreatePaymentRequestDto req1 = CreatePaymentRequestDto.builder()
                .amount(new BigDecimal("4999.00"))
                .transactionReference("UTR-FIRST-001")
                .paymentDate(LocalDate.now())
                .paymentApp("GOOGLE_PAY")
                .build();

        mockMvc.perform(post("/api/v1/license/payments/requests")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req1)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.paymentRequestStatus").value("PENDING"));

        // 2. Second payment request while first is PENDING is rejected
        CreatePaymentRequestDto req2 = CreatePaymentRequestDto.builder()
                .amount(new BigDecimal("4999.00"))
                .transactionReference("UTR-SECOND-002")
                .paymentDate(LocalDate.now())
                .paymentApp("PHONEPE")
                .build();

        mockMvc.perform(post("/api/v1/license/payments/requests")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req2)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("A payment request for your store is currently under review. Please wait for Super Admin verification."));

        // 3. Super Admin rejects or approves the first request
        LicensePaymentRequest pending = licensePaymentRequestRepository.findByTenantIdAndPaymentRequestStatus(TENANT_ID, PaymentRequestStatus.PENDING).get(0);
        pending.setPaymentRequestStatus(PaymentRequestStatus.REJECTED);
        pending.setRejectionReason("Incorrect UTR");
        licensePaymentRequestRepository.save(pending);

        // 4. Now submitting a new payment request succeeds!
        CreatePaymentRequestDto req3 = CreatePaymentRequestDto.builder()
                .amount(new BigDecimal("4999.00"))
                .transactionReference("UTR-THIRD-003")
                .paymentDate(LocalDate.now())
                .paymentApp("PAYTM")
                .build();

        mockMvc.perform(post("/api/v1/license/payments/requests")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req3)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.paymentRequestStatus").value("PENDING"));
    }

    @Test
    @DisplayName("ISS-LIC-05: Concurrent duplicate pending payment request submissions - exactly 1 succeeds")
    void testConcurrentPendingPaymentRequest_DatabaseIndexProtects() throws Exception {
        tenantLicenseRepository.save(TenantLicense.builder()
                .tenantId(TENANT_ID)
                .licensePlan(yearlyPlan)
                .licenseStatus(LicenseStatus.TRIAL_ACTIVE)
                .build());

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(2);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger rejectedCount = new AtomicInteger(0);

        for (int i = 0; i < 2; i++) {
            final int index = i;
            executor.submit(() -> {
                try {
                    startLatch.await();
                    CreatePaymentRequestDto req = CreatePaymentRequestDto.builder()
                            .amount(new BigDecimal("4999.00"))
                            .transactionReference("UTR-RACE-00" + index)
                            .paymentDate(LocalDate.now())
                            .paymentApp("GOOGLE_PAY")
                            .build();

                    licensePaymentService.submitPaymentRequest(TENANT_ID, req, null, "owner_mod3");
                    successCount.incrementAndGet();
                } catch (Exception e) {
                    rejectedCount.incrementAndGet();
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        boolean finished = doneLatch.await(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(finished).isTrue();
        assertThat(successCount.get()).isEqualTo(1);
        assertThat(rejectedCount.get()).isEqualTo(1);

        List<LicensePaymentRequest> pendingList = licensePaymentRequestRepository.findByTenantIdAndPaymentRequestStatus(TENANT_ID, PaymentRequestStatus.PENDING);
        assertThat(pendingList).hasSize(1);
    }
}

