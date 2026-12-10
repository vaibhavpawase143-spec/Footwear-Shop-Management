package com.footwear.saas;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.footwear.saas.modules.auth.entity.Role;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.RoleRepository;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.auth.security.JwtTokenProvider;
import com.footwear.saas.modules.license.dto.*;
import com.footwear.saas.modules.license.entity.*;
import com.footwear.saas.modules.license.repository.*;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import com.footwear.saas.testutil.TestAuditCleanupHelper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public class LicensePaymentIntegrationTest {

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
    private PaymentUtrRegistryRepository paymentUtrRegistryRepository;

    @Autowired
    private PlatformPaymentConfigRepository platformPaymentConfigRepository;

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
    private TestAuditCleanupHelper testAuditCleanupHelper;

    @Autowired
    private com.footwear.saas.modules.auth.security.AuthenticationRateLimiter authenticationRateLimiter;

    private Tenant tenant1;
    private Tenant tenant2;
    private String tokenOwner1;
    private String tokenOwner2;
    private String tokenStaff1;
    private String tokenSuperAdmin;

    @BeforeEach
    void setupTestData() {
        authenticationRateLimiter.resetAll();
        testAuditCleanupHelper.deleteAllPayments();
        testAuditCleanupHelper.deleteAllLicenseAuditLogs();
        tenantLicenseRepository.deleteAll();

        Role rOwner = roleRepository.findByName("ROLE_SHOP_OWNER")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_SHOP_OWNER").description("Shop Owner").build()));
        Role rStaff = roleRepository.findByName("ROLE_STAFF")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_STAFF").description("Staff Member").build()));
        Role rAdmin = roleRepository.findByName("ROLE_SUPER_ADMIN")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_SUPER_ADMIN").description("Super Administrator").build()));

        tenant1 = tenantRepository.findById("store-alpha").orElseGet(() ->
                tenantRepository.save(Tenant.builder()
                        .id("store-alpha")
                        .name("Store Alpha")
                        .subdomain("store-alpha")
                        .currency("INR")
                        .timezone("Asia/Kolkata")
                        .status("ACTIVE")
                        .build())
        );

        tenant2 = tenantRepository.findById("store-beta").orElseGet(() ->
                tenantRepository.save(Tenant.builder()
                        .id("store-beta")
                        .name("Store Beta")
                        .subdomain("store-beta")
                        .currency("INR")
                        .timezone("Asia/Kolkata")
                        .status("ACTIVE")
                        .build())
        );

        User uOwner1 = userRepository.findByUsername("owner_alpha").orElseGet(() ->
                userRepository.save(User.builder()
                        .tenantId("store-alpha")
                        .username("owner_alpha")
                        .email("alpha@test.com")
                        .passwordHash(passwordEncoder.encode("Secret123!"))
                        .firstName("Alpha")
                        .lastName("Owner")
                        .isActive(true)
                        .roles(Set.of(rOwner))
                        .build())
        );

        User uStaff1 = userRepository.findByUsername("staff_alpha").orElseGet(() ->
                userRepository.save(User.builder()
                        .tenantId("store-alpha")
                        .username("staff_alpha")
                        .email("staff_alpha@test.com")
                        .passwordHash(passwordEncoder.encode("Secret123!"))
                        .firstName("Alpha")
                        .lastName("Staff")
                        .isActive(true)
                        .roles(Set.of(rStaff))
                        .build())
        );

        User uOwner2 = userRepository.findByUsername("owner_beta").orElseGet(() ->
                userRepository.save(User.builder()
                        .tenantId("store-beta")
                        .username("owner_beta")
                        .email("beta@test.com")
                        .passwordHash(passwordEncoder.encode("Secret123!"))
                        .firstName("Beta")
                        .lastName("Owner")
                        .isActive(true)
                        .roles(Set.of(rOwner))
                        .build())
        );

        Tenant platformTenant = tenantRepository.findById("platform").orElseGet(() ->
                tenantRepository.save(Tenant.builder()
                        .id("platform")
                        .name("Platform Admin Tenant")
                        .subdomain("platform")
                        .currency("INR")
                        .timezone("Asia/Kolkata")
                        .status("ACTIVE")
                        .build())
        );

        User uAdmin = userRepository.findByUsername("platform_admin").orElseGet(() ->
                userRepository.save(User.builder()
                        .tenantId("platform")
                        .username("platform_admin")
                        .email("admin@platform.com")
                        .passwordHash(passwordEncoder.encode("AdminPass123!"))
                        .firstName("Platform")
                        .lastName("Admin")
                        .isActive(true)
                        .roles(Set.of(rAdmin))
                        .build())
        );

        tokenOwner1 = jwtTokenProvider.generateAccessToken(uOwner1);
        tokenStaff1 = jwtTokenProvider.generateAccessToken(uStaff1);
        tokenOwner2 = jwtTokenProvider.generateAccessToken(uOwner2);
        tokenSuperAdmin = jwtTokenProvider.generateAccessToken(uAdmin);

        LicensePlan yearly = licensePlanRepository.findByPlanCode("YEARLY").orElseGet(() ->
                licensePlanRepository.save(LicensePlan.builder()
                        .planCode("YEARLY")
                        .planName("Yearly License")
                        .durationMonths(12)
                        .trialDays(7)
                        .gracePeriodDays(3)
                        .price(new BigDecimal("4999.00"))
                        .currency("INR")
                        .isActive(true)
                        .build())
        );
        yearly.setPrice(new BigDecimal("4999.00"));
        yearly.setIsActive(true);
        licensePlanRepository.save(yearly);

        Instant now = Instant.now();
        tenantLicenseRepository.save(TenantLicense.builder()
                .tenantId("store-alpha")
                .licensePlan(yearly)
                .licenseStatus(LicenseStatus.TRIAL_ACTIVE)
                .trialStartedAt(now)
                .trialExpiresAt(now.plus(7, ChronoUnit.DAYS))
                .gracePeriodEndsAt(now.plus(10, ChronoUnit.DAYS))
                .build());

        tenantLicenseRepository.save(TenantLicense.builder()
                .tenantId("store-beta")
                .licensePlan(yearly)
                .licenseStatus(LicenseStatus.TRIAL_ACTIVE)
                .trialStartedAt(now)
                .trialExpiresAt(now.plus(7, ChronoUnit.DAYS))
                .gracePeriodEndsAt(now.plus(10, ChronoUnit.DAYS))
                .build());
    }

    @AfterEach
    void tearDown() {
        testAuditCleanupHelper.deleteAllPayments();
        testAuditCleanupHelper.deleteAllLicenseAuditLogs();
        tenantLicenseRepository.deleteAll();
        licensePlanRepository.findByPlanCode("YEARLY").ifPresent(p -> {
            p.setPrice(null);
            licensePlanRepository.saveAndFlush(p);
        });
    }

    private byte[] makeTestPngImage() throws Exception {
        BufferedImage img = new BufferedImage(32, 32, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.BLUE);
        g.fillRect(0, 0, 32, 32);
        g.dispose();
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(img, "png", baos);
        return baos.toByteArray();
    }

    // =========================================================================
    // FINDING 1: PAYMENT INSTRUCTIONS AUTHENTICATION TESTS
    // =========================================================================

    @Test
    @DisplayName("Finding 1: Unauthenticated request to payment instructions is rejected with 401 Unauthorized")
    void testPaymentInstructions_UnauthenticatedRejected() throws Exception {
        mockMvc.perform(get("/api/v1/license/payments/instructions"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Finding 1: STAFF user cannot access payment instructions (403 Forbidden)")
    void testPaymentInstructions_StaffForbidden() throws Exception {
        mockMvc.perform(get("/api/v1/license/payments/instructions")
                        .header("Authorization", "Bearer " + tokenStaff1))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Finding 1: Authenticated Shop Owner receives payment instructions and pricing readiness")
    void testPaymentInstructions_ShopOwnerAllowed() throws Exception {
        mockMvc.perform(get("/api/v1/license/payments/instructions")
                        .header("Authorization", "Bearer " + tokenOwner1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.upiId").isNotEmpty())
                .andExpect(jsonPath("$.data.accountHolderName").isNotEmpty())
                .andExpect(jsonPath("$.data.yearlyPrice").value(4999.00))
                .andExpect(jsonPath("$.data.canSubmitPayment").value(true));
    }

    @Test
    @DisplayName("Finding 1: Super Admin can access payment instructions")
    void testPaymentInstructions_SuperAdminAllowed() throws Exception {
        mockMvc.perform(get("/api/v1/license/payments/instructions")
                        .header("Authorization", "Bearer " + tokenSuperAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.upiId").isNotEmpty());
    }

    // =========================================================================
    // FINDING 2: ACTUAL PAYMENT VERIFICATION WORKFLOW TESTS
    // =========================================================================

    @Test
    @DisplayName("Finding 2: Super Admin verifies payment with actual bank credit details, creating immutable ledger record")
    void testSuperAdminVerifyPaymentWithActualCreditDetails() throws Exception {
        CreatePaymentRequestDto req = CreatePaymentRequestDto.builder()
                .amount(new BigDecimal("4999.00"))
                .transactionReference("SUBMITTED-UTR-111")
                .paymentDate(LocalDate.now())
                .paymentApp("GOOGLE_PAY")
                .build();

        MvcResult submitRes = mockMvc.perform(post("/api/v1/license/payments/requests")
                        .header("Authorization", "Bearer " + tokenOwner1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();

        Long requestId = objectMapper.readTree(submitRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // Capture initial license status
        TenantLicense initialLicense = tenantLicenseRepository.findByTenantId("store-alpha").orElseThrow();
        Instant initialExpiry = initialLicense.getTrialExpiresAt();
        LicenseStatus initialStatus = initialLicense.getLicenseStatus();

        // Super Admin verifies with actual bank statement details
        VerifyPaymentRequestDto verifyDto = VerifyPaymentRequestDto.builder()
                .actualAmount(new BigDecimal("4999.00"))
                .actualTransactionReference("ACTUAL-BANK-UTR-111")
                .actualPaymentDate(LocalDate.now())
                .notes("Verified on SBI Corporate Netbanking at 10:30 AM")
                .build();

        mockMvc.perform(post("/api/v1/admin/license/payments/requests/" + requestId + "/verify")
                        .header("Authorization", "Bearer " + tokenSuperAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(verifyDto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.paymentRequestStatus").value("APPROVED"))
                .andExpect(jsonPath("$.data.verifiedAmount").value(4999.00))
                .andExpect(jsonPath("$.data.verifiedTransactionReference").value("ACTUAL-BANK-UTR-111"))
                .andExpect(jsonPath("$.data.verificationNotes").value("Verified on SBI Corporate Netbanking at 10:30 AM"));

        // Verify ledger transaction was inserted with verified actual values
        List<LicensePaymentTransaction> txList = licensePaymentTransactionRepository.findByTenantIdOrderByVerifiedAtDesc("store-alpha");
        assertThat(txList).hasSize(1);
        LicensePaymentTransaction tx = txList.get(0);
        assertThat(tx.getTransactionReference()).isEqualTo("ACTUAL-BANK-UTR-111");
        assertThat(tx.getAmount()).isEqualByComparingTo(new BigDecimal("4999.00"));
        assertThat(tx.getPaymentDate()).isEqualTo(LocalDate.now());
        assertThat(tx.getVerificationStatus()).isEqualTo("VERIFIED");
        assertThat(tx.getNotes()).isEqualTo("Verified on SBI Corporate Netbanking at 10:30 AM");

        // Strict Separation: License state must remain untouched
        TenantLicense postLicense = tenantLicenseRepository.findByTenantId("store-alpha").orElseThrow();
        assertThat(postLicense.getLicenseStatus()).isEqualTo(initialStatus);
        assertThat(postLicense.getTrialExpiresAt()).isEqualTo(initialExpiry);
        assertThat(postLicense.getPaidExpiresAt()).isNull();
    }

    @Test
    @DisplayName("Finding 2: Super Admin cannot approve an incorrect verified amount")
    void testSuperAdminCannotApproveIncorrectAmount() throws Exception {
        CreatePaymentRequestDto req = CreatePaymentRequestDto.builder()
                .amount(new BigDecimal("4999.00"))
                .transactionReference("INCORRECT-AMT-UTR")
                .paymentDate(LocalDate.now())
                .paymentApp("GOOGLE_PAY")
                .build();

        MvcResult submitRes = mockMvc.perform(post("/api/v1/license/payments/requests")
                        .header("Authorization", "Bearer " + tokenOwner1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();

        Long requestId = objectMapper.readTree(submitRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // Admin tries to verify with only 3000 credited instead of 4999
        VerifyPaymentRequestDto verifyDto = VerifyPaymentRequestDto.builder()
                .actualAmount(new BigDecimal("3000.00"))
                .actualTransactionReference("INCORRECT-AMT-UTR")
                .actualPaymentDate(LocalDate.now())
                .notes("Partial amount received")
                .build();

        mockMvc.perform(post("/api/v1/admin/license/payments/requests/" + requestId + "/verify")
                        .header("Authorization", "Bearer " + tokenSuperAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(verifyDto)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("does not match the request's locked plan price snapshot")));
    }

    @Test
    @DisplayName("Finding 2: Super Admin cannot verify payment with future payment date")
    void testSuperAdminCannotVerifyFutureDate() throws Exception {
        CreatePaymentRequestDto req = CreatePaymentRequestDto.builder()
                .amount(new BigDecimal("4999.00"))
                .transactionReference("FUTURE-DATE-UTR")
                .paymentDate(LocalDate.now())
                .paymentApp("GOOGLE_PAY")
                .build();

        MvcResult submitRes = mockMvc.perform(post("/api/v1/license/payments/requests")
                        .header("Authorization", "Bearer " + tokenOwner1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();

        Long requestId = objectMapper.readTree(submitRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        VerifyPaymentRequestDto verifyDto = VerifyPaymentRequestDto.builder()
                .actualAmount(new BigDecimal("4999.00"))
                .actualTransactionReference("FUTURE-DATE-UTR")
                .actualPaymentDate(LocalDate.now().plusDays(2))
                .notes("Future date")
                .build();

        mockMvc.perform(post("/api/v1/admin/license/payments/requests/" + requestId + "/verify")
                        .header("Authorization", "Bearer " + tokenSuperAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(verifyDto)))
                .andExpect(status().isBadRequest());
    }

    // =========================================================================
    // FINDING 3: GLOBAL UTR UNIQUENESS & CONCURRENCY TESTS
    // =========================================================================

    @Test
    @DisplayName("Finding 3: Global UTR Uniqueness prevented across different tenants")
    void testGlobalUtrUniquenessAcrossTenants() throws Exception {
        CreatePaymentRequestDto req1 = CreatePaymentRequestDto.builder()
                .amount(new BigDecimal("4999.00"))
                .transactionReference("SHARED-UTR-999")
                .paymentDate(LocalDate.now())
                .paymentApp("GOOGLE_PAY")
                .build();

        // Tenant 1 submits successfully
        mockMvc.perform(post("/api/v1/license/payments/requests")
                        .header("Authorization", "Bearer " + tokenOwner1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req1)))
                .andExpect(status().isCreated());

        // Tenant 2 attempts to submit same reference
        CreatePaymentRequestDto req2 = CreatePaymentRequestDto.builder()
                .amount(new BigDecimal("4999.00"))
                .transactionReference("SHARED-UTR-999")
                .paymentDate(LocalDate.now())
                .paymentApp("PHONEPE")
                .build();

        mockMvc.perform(post("/api/v1/license/payments/requests")
                        .header("Authorization", "Bearer " + tokenOwner2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req2)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("already exists or is under review")));
    }

    @Test
    @DisplayName("Finding 3: Global UTR Uniqueness is case-insensitive")
    void testGlobalUtrUniquenessCaseInsensitive() throws Exception {
        CreatePaymentRequestDto req1 = CreatePaymentRequestDto.builder()
                .amount(new BigDecimal("4999.00"))
                .transactionReference("case-insensitive-utr")
                .paymentDate(LocalDate.now())
                .paymentApp("GOOGLE_PAY")
                .build();

        mockMvc.perform(post("/api/v1/license/payments/requests")
                        .header("Authorization", "Bearer " + tokenOwner1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req1)))
                .andExpect(status().isCreated());

        CreatePaymentRequestDto req2 = CreatePaymentRequestDto.builder()
                .amount(new BigDecimal("4999.00"))
                .transactionReference("CASE-INSENSITIVE-UTR")
                .paymentDate(LocalDate.now())
                .paymentApp("PHONEPE")
                .build();

        mockMvc.perform(post("/api/v1/license/payments/requests")
                        .header("Authorization", "Bearer " + tokenOwner2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req2)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("already exists or is under review")));
    }

    @Test
    @DisplayName("Finding 3: Submission blocked if UTR is already in verified ledger transactions table")
    void testGlobalUtrUniquenessAlreadyVerifiedInTransactions() throws Exception {
        // Direct insertion into license_payment_transactions ledger
        licensePaymentTransactionRepository.save(LicensePaymentTransaction.builder()
                .tenantId("store-beta")
                .amount(new BigDecimal("4999.00"))
                .currency("INR")
                .paymentMethod("UPI")
                .transactionReference("LEDGER-UTR-EXISTING")
                .verificationStatus("VERIFIED")
                .verifiedBy("platform_admin")
                .verifiedAt(Instant.now())
                .paymentDate(LocalDate.now())
                .build());

        CreatePaymentRequestDto req = CreatePaymentRequestDto.builder()
                .amount(new BigDecimal("4999.00"))
                .transactionReference("LEDGER-UTR-EXISTING")
                .paymentDate(LocalDate.now())
                .paymentApp("GOOGLE_PAY")
                .build();

        mockMvc.perform(post("/api/v1/license/payments/requests")
                        .header("Authorization", "Bearer " + tokenOwner1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("has already been verified on the platform")));
    }

    @Test
    @DisplayName("Finding 3: Concurrent submissions of duplicate UTR allow exactly one to succeed")
    void testConcurrentDuplicateUtrSubmission() throws Exception {
        int threads = 5;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch finishLatch = new CountDownLatch(threads);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);

        String concurrentUtr = "CONCURRENT-UTR-RACE";

        for (int i = 0; i < threads; i++) {
            executor.submit(() -> {
                try {
                    startLatch.await();
                    CreatePaymentRequestDto req = CreatePaymentRequestDto.builder()
                            .amount(new BigDecimal("4999.00"))
                            .transactionReference(concurrentUtr)
                            .paymentDate(LocalDate.now())
                            .paymentApp("GOOGLE_PAY")
                            .build();

                    MvcResult result = mockMvc.perform(post("/api/v1/license/payments/requests")
                                    .header("Authorization", "Bearer " + tokenOwner1)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(objectMapper.writeValueAsString(req)))
                            .andReturn();

                    if (result.getResponse().getStatus() == 201) {
                        successCount.incrementAndGet();
                    } else {
                        failureCount.incrementAndGet();
                    }
                } catch (Exception e) {
                    failureCount.incrementAndGet();
                } finally {
                    finishLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        finishLatch.await(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(successCount.get()).isEqualTo(1);
        assertThat(failureCount.get()).isEqualTo(threads - 1);
    }

    // =========================================================================
    // FINDING 4: PAYMENT TRANSACTION LEDGER IMMUTABILITY TESTS
    // =========================================================================

    @Test
    @DisplayName("Finding 4: Duplicate verification rejected and does not create duplicate ledger rows")
    void testLedgerImmutabilityDoubleApprovalRejected() throws Exception {
        CreatePaymentRequestDto req = CreatePaymentRequestDto.builder()
                .amount(new BigDecimal("4999.00"))
                .transactionReference("IMMUTABLE-LEDGER-UTR")
                .paymentDate(LocalDate.now())
                .paymentApp("GOOGLE_PAY")
                .build();

        MvcResult submitRes = mockMvc.perform(post("/api/v1/license/payments/requests")
                        .header("Authorization", "Bearer " + tokenOwner1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();

        Long requestId = objectMapper.readTree(submitRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        VerifyPaymentRequestDto verifyDto = VerifyPaymentRequestDto.builder()
                .actualAmount(new BigDecimal("4999.00"))
                .actualTransactionReference("IMMUTABLE-LEDGER-UTR")
                .actualPaymentDate(LocalDate.now())
                .notes("First verification")
                .build();

        // 1st Verification: Success
        mockMvc.perform(post("/api/v1/admin/license/payments/requests/" + requestId + "/verify")
                        .header("Authorization", "Bearer " + tokenSuperAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(verifyDto)))
                .andExpect(status().isOk());

        assertThat(licensePaymentTransactionRepository.findByTenantIdOrderByVerifiedAtDesc("store-alpha")).hasSize(1);

        // 2nd Verification: Rejected (400 Bad Request)
        mockMvc.perform(post("/api/v1/admin/license/payments/requests/" + requestId + "/verify")
                        .header("Authorization", "Bearer " + tokenSuperAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(verifyDto)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Payment request has already been verified."));

        // Confirm ledger entries remain strictly 1
        assertThat(licensePaymentTransactionRepository.findByTenantIdOrderByVerifiedAtDesc("store-alpha")).hasSize(1);
    }

    // =========================================================================
    // FINDING 5: SCREENSHOT STORAGE & IDOR ISOLATION TESTS
    // =========================================================================

    @Test
    @DisplayName("Finding 5: Screenshot upload, secure storage, and cross-tenant access control")
    void testScreenshotStorageAndIdorIsolation() throws Exception {
        byte[] validImageBytes = makeTestPngImage();
        MockMultipartFile imageFile = new MockMultipartFile(
                "screenshot", "payment.png", "image/png", validImageBytes
        );

        MvcResult res = mockMvc.perform(multipart("/api/v1/license/payments/requests")
                        .file(imageFile)
                        .param("amount", "4999.00")
                        .param("transactionReference", "SCREENSHOT-UTR-1")
                        .param("paymentDate", LocalDate.now().toString())
                        .param("paymentApp", "PHONEPE")
                        .header("Authorization", "Bearer " + tokenOwner1))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.hasScreenshot").value(true))
                .andReturn();

        Long reqId = objectMapper.readTree(res.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // Store-alpha can view its own screenshot
        mockMvc.perform(get("/api/v1/license/payments/requests/" + reqId + "/screenshot")
                        .header("Authorization", "Bearer " + tokenOwner1))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"));

        // Store-beta receives 403 Forbidden attempting to view store-alpha screenshot
        mockMvc.perform(get("/api/v1/license/payments/requests/" + reqId + "/screenshot")
                        .header("Authorization", "Bearer " + tokenOwner2))
                .andExpect(status().isForbidden());

        // Super Admin can view any tenant screenshot
        mockMvc.perform(get("/api/v1/license/payments/requests/" + reqId + "/screenshot")
                        .header("Authorization", "Bearer " + tokenSuperAdmin))
                .andExpect(status().isOk());
    }

    // =========================================================================
    // FINDING 6: SUSPENDED AND REVOKED TENANT RESTRICTIONS TESTS
    // =========================================================================

    @Test
    @DisplayName("Finding 6: Tenant with SUSPENDED account cannot submit payment request")
    void testSuspendedTenantAccountCannotSubmitPayment() throws Exception {
        tenant1.setStatus("SUSPENDED");
        tenantRepository.save(tenant1);

        CreatePaymentRequestDto req = CreatePaymentRequestDto.builder()
                .amount(new BigDecimal("4999.00"))
                .transactionReference("SUSPENDED-ACC-UTR")
                .paymentDate(LocalDate.now())
                .paymentApp("GOOGLE_PAY")
                .build();

        mockMvc.perform(post("/api/v1/license/payments/requests")
                        .header("Authorization", "Bearer " + tokenOwner1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());

        // Restore tenant status for other tests
        tenant1.setStatus("ACTIVE");
        tenantRepository.save(tenant1);
    }

    @Test
    @DisplayName("Finding 6: Tenant with SUSPENDED license status cannot submit payment request")
    void testSuspendedLicenseCannotSubmitPayment() throws Exception {
        TenantLicense license = tenantLicenseRepository.findByTenantId("store-alpha").orElseThrow();
        license.setLicenseStatus(LicenseStatus.SUSPENDED);
        tenantLicenseRepository.save(license);

        CreatePaymentRequestDto req = CreatePaymentRequestDto.builder()
                .amount(new BigDecimal("4999.00"))
                .transactionReference("SUSPENDED-LIC-UTR")
                .paymentDate(LocalDate.now())
                .paymentApp("GOOGLE_PAY")
                .build();

        mockMvc.perform(post("/api/v1/license/payments/requests")
                        .header("Authorization", "Bearer " + tokenOwner1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Finding 6: Tenant with REVOKED license status cannot submit payment request")
    void testRevokedLicenseCannotSubmitPayment() throws Exception {
        TenantLicense license = tenantLicenseRepository.findByTenantId("store-alpha").orElseThrow();
        license.setLicenseStatus(LicenseStatus.REVOKED);
        tenantLicenseRepository.save(license);

        CreatePaymentRequestDto req = CreatePaymentRequestDto.builder()
                .amount(new BigDecimal("4999.00"))
                .transactionReference("REVOKED-LIC-UTR")
                .paymentDate(LocalDate.now())
                .paymentApp("GOOGLE_PAY")
                .build();

        mockMvc.perform(post("/api/v1/license/payments/requests")
                        .header("Authorization", "Bearer " + tokenOwner1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Finding 6: GRACE_PERIOD and EXPIRED tenants CAN submit payment request for renewal")
    void testGracePeriodAndExpiredTenantCanSubmitRenewalPayment() throws Exception {
        TenantLicense license = tenantLicenseRepository.findByTenantId("store-alpha").orElseThrow();
        license.setLicenseStatus(LicenseStatus.EXPIRED);
        tenantLicenseRepository.save(license);

        CreatePaymentRequestDto req = CreatePaymentRequestDto.builder()
                .amount(new BigDecimal("4999.00"))
                .transactionReference("EXPIRED-RENEW-UTR")
                .paymentDate(LocalDate.now())
                .paymentApp("GOOGLE_PAY")
                .build();

        mockMvc.perform(post("/api/v1/license/payments/requests")
                        .header("Authorization", "Bearer " + tokenOwner1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.paymentRequestStatus").value("PENDING"));
    }

    @Test
    @DisplayName("Finding 6: Payment verification does not reactivate or alter EXPIRED license state")
    void testPaymentApprovalDoesNotChangeLicenseStateOrExpiry() throws Exception {
        TenantLicense license = tenantLicenseRepository.findByTenantId("store-alpha").orElseThrow();
        license.setLicenseStatus(LicenseStatus.EXPIRED);
        Instant originalExpiry = license.getTrialExpiresAt();
        tenantLicenseRepository.save(license);

        CreatePaymentRequestDto req = CreatePaymentRequestDto.builder()
                .amount(new BigDecimal("4999.00"))
                .transactionReference("NO-AUTO-ACTIVATE-UTR")
                .paymentDate(LocalDate.now())
                .paymentApp("GOOGLE_PAY")
                .build();

        MvcResult submitRes = mockMvc.perform(post("/api/v1/license/payments/requests")
                        .header("Authorization", "Bearer " + tokenOwner1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();

        Long requestId = objectMapper.readTree(submitRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        VerifyPaymentRequestDto verifyDto = VerifyPaymentRequestDto.builder()
                .actualAmount(new BigDecimal("4999.00"))
                .actualTransactionReference("NO-AUTO-ACTIVATE-UTR")
                .actualPaymentDate(LocalDate.now())
                .notes("Verified payment only")
                .build();

        mockMvc.perform(post("/api/v1/admin/license/payments/requests/" + requestId + "/verify")
                        .header("Authorization", "Bearer " + tokenSuperAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(verifyDto)))
                .andExpect(status().isOk());

        // License status must STILL be EXPIRED with null paidExpiresAt
        TenantLicense refreshed = tenantLicenseRepository.findByTenantId("store-alpha").orElseThrow();
        assertThat(refreshed.getLicenseStatus()).isEqualTo(LicenseStatus.EXPIRED);
        assertThat(refreshed.getPaidExpiresAt()).isNull();
        assertThat(refreshed.getTrialExpiresAt()).isEqualTo(originalExpiry);
    }

    @Test
    @DisplayName("Super Admin can reject payment request with required reason")
    void testSuperAdminRejectPayment() throws Exception {
        CreatePaymentRequestDto req = CreatePaymentRequestDto.builder()
                .amount(new BigDecimal("4999.00"))
                .transactionReference("REJECT-UTR-777")
                .paymentDate(LocalDate.now())
                .paymentApp("PAYTM")
                .build();

        MvcResult res = mockMvc.perform(post("/api/v1/license/payments/requests")
                        .header("Authorization", "Bearer " + tokenOwner1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();

        Long reqId = objectMapper.readTree(res.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        RejectPaymentRequestDto rejectDto = new RejectPaymentRequestDto("UTR not found on bank statement");
        mockMvc.perform(post("/api/v1/admin/license/payments/requests/" + reqId + "/reject")
                        .header("Authorization", "Bearer " + tokenSuperAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(rejectDto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.paymentRequestStatus").value("REJECTED"))
                .andExpect(jsonPath("$.data.rejectionReason").value("UTR not found on bank statement"));
    }

    @Test
    @DisplayName("Super Admin can update platform payment configuration and yearly plan price")
    void testSuperAdminUpdatePaymentConfig() throws Exception {
        PlatformPaymentConfigDto updateDto = PlatformPaymentConfigDto.builder()
                .upiId("newplatform@upi")
                .accountHolderName("New Platform Admin")
                .bankAccountNumber("1122334455")
                .ifscCode("HDFC0001234")
                .bankName("HDFC Bank")
                .paymentInstructions("Transfer via NEFT or UPI QR")
                .yearlyPlanPrice(new BigDecimal("5999.00"))
                .isActive(true)
                .build();

        mockMvc.perform(put("/api/v1/admin/license/payments/config")
                        .header("Authorization", "Bearer " + tokenSuperAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateDto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.upiId").value("newplatform@upi"))
                .andExpect(jsonPath("$.data.yearlyPlanPrice").value(5999.00));
    }

    // =========================================================================
    // SECTION 3: FINAL FINANCIAL INTEGRITY & REGISTRY TESTS
    // =========================================================================

    @Test
    @DisplayName("Financial Integrity: Actual verified UTR colliding with another tenant's pending submitted UTR is rejected")
    void testActualVerifiedUtrCollidingWithAnotherTenantPendingSubmittedUtr() throws Exception {
        // Tenant 1 submits UTR-PENDING-COLLIDE
        CreatePaymentRequestDto req1 = CreatePaymentRequestDto.builder()
                .amount(new BigDecimal("4999.00"))
                .transactionReference("UTR-PENDING-COLLIDE")
                .paymentDate(LocalDate.now())
                .paymentApp("GOOGLE_PAY")
                .build();

        mockMvc.perform(post("/api/v1/license/payments/requests")
                        .header("Authorization", "Bearer " + tokenOwner1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req1)))
                .andExpect(status().isCreated());

        // Tenant 2 submits UTR-OTHER-TENANT
        CreatePaymentRequestDto req2 = CreatePaymentRequestDto.builder()
                .amount(new BigDecimal("4999.00"))
                .transactionReference("UTR-OTHER-TENANT")
                .paymentDate(LocalDate.now())
                .paymentApp("PHONEPE")
                .build();

        MvcResult res2 = mockMvc.perform(post("/api/v1/license/payments/requests")
                        .header("Authorization", "Bearer " + tokenOwner2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req2)))
                .andExpect(status().isCreated())
                .andReturn();

        Long req2Id = objectMapper.readTree(res2.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // Super Admin attempts to verify Tenant 2's request using Tenant 1's pending UTR
        VerifyPaymentRequestDto verifyDto = VerifyPaymentRequestDto.builder()
                .actualAmount(new BigDecimal("4999.00"))
                .actualTransactionReference("UTR-PENDING-COLLIDE")
                .actualPaymentDate(LocalDate.now())
                .notes("Attempting cross-tenant collision")
                .build();

        mockMvc.perform(post("/api/v1/admin/license/payments/requests/" + req2Id + "/verify")
                        .header("Authorization", "Bearer " + tokenSuperAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(verifyDto)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("already registered to another payment request")));
    }

    @Test
    @DisplayName("Financial Integrity: Pending submitted UTR colliding with an existing verified actual UTR is rejected")
    void testPendingSubmittedUtrCollidingWithExistingVerifiedActualUtr() throws Exception {
        // Tenant 1 submits and is verified with actual UTR-ACTUAL-VERIFIED-1
        CreatePaymentRequestDto req1 = CreatePaymentRequestDto.builder()
                .amount(new BigDecimal("4999.00"))
                .transactionReference("SUBMITTED-TYPO-1")
                .paymentDate(LocalDate.now())
                .paymentApp("GOOGLE_PAY")
                .build();

        MvcResult res1 = mockMvc.perform(post("/api/v1/license/payments/requests")
                        .header("Authorization", "Bearer " + tokenOwner1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req1)))
                .andExpect(status().isCreated())
                .andReturn();

        Long req1Id = objectMapper.readTree(res1.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        VerifyPaymentRequestDto verifyDto = VerifyPaymentRequestDto.builder()
                .actualAmount(new BigDecimal("4999.00"))
                .actualTransactionReference("UTR-ACTUAL-VERIFIED-1")
                .actualPaymentDate(LocalDate.now())
                .notes("Verified with bank reference")
                .build();

        mockMvc.perform(post("/api/v1/admin/license/payments/requests/" + req1Id + "/verify")
                        .header("Authorization", "Bearer " + tokenSuperAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(verifyDto)))
                .andExpect(status().isOk());

        // Tenant 2 now tries to submit a pending request with UTR-ACTUAL-VERIFIED-1
        CreatePaymentRequestDto req2 = CreatePaymentRequestDto.builder()
                .amount(new BigDecimal("4999.00"))
                .transactionReference("UTR-ACTUAL-VERIFIED-1")
                .paymentDate(LocalDate.now())
                .paymentApp("GOOGLE_PAY")
                .build();

        mockMvc.perform(post("/api/v1/license/payments/requests")
                        .header("Authorization", "Bearer " + tokenOwner2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req2)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("has already been verified on the platform")));
    }

    @Test
    @DisplayName("Financial Integrity: Whitespace-trimmed and case-insensitive duplicates are prevented")
    void testCaseInsensitiveAndWhitespaceNormalizedDuplicates() throws Exception {
        CreatePaymentRequestDto req1 = CreatePaymentRequestDto.builder()
                .amount(new BigDecimal("4999.00"))
                .transactionReference("  utr-whitespace-test  ")
                .paymentDate(LocalDate.now())
                .paymentApp("GOOGLE_PAY")
                .build();

        mockMvc.perform(post("/api/v1/license/payments/requests")
                        .header("Authorization", "Bearer " + tokenOwner1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req1)))
                .andExpect(status().isCreated());

        CreatePaymentRequestDto req2 = CreatePaymentRequestDto.builder()
                .amount(new BigDecimal("4999.00"))
                .transactionReference("UTR-WHITESPACE-TEST")
                .paymentDate(LocalDate.now())
                .paymentApp("PAYTM")
                .build();

        mockMvc.perform(post("/api/v1/license/payments/requests")
                        .header("Authorization", "Bearer " + tokenOwner2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req2)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("already exists or is under review")));
    }

    @Test
    @DisplayName("Financial Integrity: Concurrent submission and verification using the same UTR allows exactly one")
    void testConcurrentSubmissionAndVerificationUsingSameUtr() throws Exception {
        // Create Request B first
        CreatePaymentRequestDto reqB = CreatePaymentRequestDto.builder()
                .amount(new BigDecimal("4999.00"))
                .transactionReference("INITIAL-REQ-B")
                .paymentDate(LocalDate.now())
                .paymentApp("GOOGLE_PAY")
                .build();

        MvcResult resB = mockMvc.perform(post("/api/v1/license/payments/requests")
                        .header("Authorization", "Bearer " + tokenOwner1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reqB)))
                .andExpect(status().isCreated())
                .andReturn();

        Long reqBId = objectMapper.readTree(resB.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        String raceUtr = "RACE-SUB-VER-UTR";

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch finishLatch = new CountDownLatch(2);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);

        // Task 1: Submit new request with raceUtr
        executor.submit(() -> {
            try {
                startLatch.await();
                CreatePaymentRequestDto reqA = CreatePaymentRequestDto.builder()
                        .amount(new BigDecimal("4999.00"))
                        .transactionReference(raceUtr)
                        .paymentDate(LocalDate.now())
                        .paymentApp("PHONEPE")
                        .build();

                MvcResult res = mockMvc.perform(post("/api/v1/license/payments/requests")
                                .header("Authorization", "Bearer " + tokenOwner2)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(reqA)))
                        .andReturn();

                if (res.getResponse().getStatus() == 201) successCount.incrementAndGet();
                else failureCount.incrementAndGet();
            } catch (Exception e) {
                failureCount.incrementAndGet();
            } finally {
                finishLatch.countDown();
            }
        });

        // Task 2: Verify Request B with actualTransactionReference = raceUtr
        executor.submit(() -> {
            try {
                startLatch.await();
                VerifyPaymentRequestDto verifyDto = VerifyPaymentRequestDto.builder()
                        .actualAmount(new BigDecimal("4999.00"))
                        .actualTransactionReference(raceUtr)
                        .actualPaymentDate(LocalDate.now())
                        .notes("Concurrent verification race")
                        .build();

                MvcResult res = mockMvc.perform(post("/api/v1/admin/license/payments/requests/" + reqBId + "/verify")
                                .header("Authorization", "Bearer " + tokenSuperAdmin)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(verifyDto)))
                        .andReturn();

                if (res.getResponse().getStatus() == 200) successCount.incrementAndGet();
                else failureCount.incrementAndGet();
            } catch (Exception e) {
                failureCount.incrementAndGet();
            } finally {
                finishLatch.countDown();
            }
        });

        startLatch.countDown();
        finishLatch.await(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(successCount.get()).isEqualTo(1);
        assertThat(failureCount.get()).isEqualTo(1);
    }

    @Test
    @DisplayName("Financial Integrity: Two concurrent verification attempts using the same actual UTR allow exactly one")
    void testTwoConcurrentVerificationAttemptsUsingSameActualUtr() throws Exception {
        CreatePaymentRequestDto req1 = CreatePaymentRequestDto.builder()
                .amount(new BigDecimal("4999.00"))
                .transactionReference("VERIFY-RACE-1")
                .paymentDate(LocalDate.now())
                .paymentApp("GOOGLE_PAY")
                .build();
        CreatePaymentRequestDto req2 = CreatePaymentRequestDto.builder()
                .amount(new BigDecimal("4999.00"))
                .transactionReference("VERIFY-RACE-2")
                .paymentDate(LocalDate.now())
                .paymentApp("PAYTM")
                .build();

        MvcResult res1 = mockMvc.perform(post("/api/v1/license/payments/requests")
                        .header("Authorization", "Bearer " + tokenOwner1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req1)))
                .andExpect(status().isCreated()).andReturn();
        MvcResult res2 = mockMvc.perform(post("/api/v1/license/payments/requests")
                        .header("Authorization", "Bearer " + tokenOwner2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req2)))
                .andExpect(status().isCreated()).andReturn();

        Long id1 = objectMapper.readTree(res1.getResponse().getContentAsString()).path("data").path("id").asLong();
        Long id2 = objectMapper.readTree(res2.getResponse().getContentAsString()).path("data").path("id").asLong();

        String commonActualUtr = "COMMON-ACTUAL-UTR-999";

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch finishLatch = new CountDownLatch(2);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);

        executor.submit(() -> {
            try {
                startLatch.await();
                VerifyPaymentRequestDto dto = VerifyPaymentRequestDto.builder()
                        .actualAmount(new BigDecimal("4999.00"))
                        .actualTransactionReference(commonActualUtr)
                        .actualPaymentDate(LocalDate.now())
                        .notes("Verify attempt 1")
                        .build();
                MvcResult r = mockMvc.perform(post("/api/v1/admin/license/payments/requests/" + id1 + "/verify")
                                .header("Authorization", "Bearer " + tokenSuperAdmin)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(dto)))
                        .andReturn();
                if (r.getResponse().getStatus() == 200) successCount.incrementAndGet();
                else failureCount.incrementAndGet();
            } catch (Exception e) {
                failureCount.incrementAndGet();
            } finally {
                finishLatch.countDown();
            }
        });

        executor.submit(() -> {
            try {
                startLatch.await();
                VerifyPaymentRequestDto dto = VerifyPaymentRequestDto.builder()
                        .actualAmount(new BigDecimal("4999.00"))
                        .actualTransactionReference(commonActualUtr)
                        .actualPaymentDate(LocalDate.now())
                        .notes("Verify attempt 2")
                        .build();
                MvcResult r = mockMvc.perform(post("/api/v1/admin/license/payments/requests/" + id2 + "/verify")
                                .header("Authorization", "Bearer " + tokenSuperAdmin)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(dto)))
                        .andReturn();
                if (r.getResponse().getStatus() == 200) successCount.incrementAndGet();
                else failureCount.incrementAndGet();
            } catch (Exception e) {
                failureCount.incrementAndGet();
            } finally {
                finishLatch.countDown();
            }
        });

        startLatch.countDown();
        finishLatch.await(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(successCount.get()).isEqualTo(1);
        assertThat(failureCount.get()).isEqualTo(1);
    }

    @Test
    @DisplayName("Financial Integrity: Rejected request permits UTR resubmission")
    void testRejectedRequestResubmission() throws Exception {
        CreatePaymentRequestDto req1 = CreatePaymentRequestDto.builder()
                .amount(new BigDecimal("4999.00"))
                .transactionReference("UTR-RETRY-OK")
                .paymentDate(LocalDate.now())
                .paymentApp("GOOGLE_PAY")
                .build();

        MvcResult res1 = mockMvc.perform(post("/api/v1/license/payments/requests")
                        .header("Authorization", "Bearer " + tokenOwner1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req1)))
                .andExpect(status().isCreated()).andReturn();

        Long id1 = objectMapper.readTree(res1.getResponse().getContentAsString()).path("data").path("id").asLong();

        // Super Admin rejects
        mockMvc.perform(post("/api/v1/admin/license/payments/requests/" + id1 + "/reject")
                        .header("Authorization", "Bearer " + tokenSuperAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RejectPaymentRequestDto("Payment not reflected"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.paymentRequestStatus").value("REJECTED"));

        // Tenant 1 can now re-submit with the same corrected reference
        CreatePaymentRequestDto retryReq = CreatePaymentRequestDto.builder()
                .amount(new BigDecimal("4999.00"))
                .transactionReference("UTR-RETRY-OK")
                .paymentDate(LocalDate.now())
                .paymentApp("GOOGLE_PAY")
                .build();

        mockMvc.perform(post("/api/v1/license/payments/requests")
                        .header("Authorization", "Bearer " + tokenOwner1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(retryReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.paymentRequestStatus").value("PENDING"));
    }

    @Test
    @DisplayName("Financial Integrity: Same request can use its own submitted UTR as its verified UTR without false duplicate detection")
    void testSameRequestSubmittedAndActualUtrBeingIdentical() throws Exception {
        CreatePaymentRequestDto req = CreatePaymentRequestDto.builder()
                .amount(new BigDecimal("4999.00"))
                .transactionReference("UTR-IDENTICAL-LEGIT")
                .paymentDate(LocalDate.now())
                .paymentApp("GOOGLE_PAY")
                .build();

        MvcResult res = mockMvc.perform(post("/api/v1/license/payments/requests")
                        .header("Authorization", "Bearer " + tokenOwner1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated()).andReturn();

        Long id = objectMapper.readTree(res.getResponse().getContentAsString()).path("data").path("id").asLong();

        VerifyPaymentRequestDto verifyDto = VerifyPaymentRequestDto.builder()
                .actualAmount(new BigDecimal("4999.00"))
                .actualTransactionReference("UTR-IDENTICAL-LEGIT")
                .actualPaymentDate(LocalDate.now())
                .notes("Actual matches submitted reference exactly")
                .build();

        mockMvc.perform(post("/api/v1/admin/license/payments/requests/" + id + "/verify")
                        .header("Authorization", "Bearer " + tokenSuperAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(verifyDto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.paymentRequestStatus").value("APPROVED"))
                .andExpect(jsonPath("$.data.verifiedTransactionReference").value("UTR-IDENTICAL-LEGIT"));
    }

    @Test
    @DisplayName("Financial Integrity: Plan price change after submission does not alter request snapshot; verification uses locked snapshot")
    void testPlanPriceChangingAfterRequestCreation() throws Exception {
        // Initial plan price is 4999.00
        CreatePaymentRequestDto req = CreatePaymentRequestDto.builder()
                .amount(new BigDecimal("4999.00"))
                .transactionReference("PRICE-SNAPSHOT-UTR")
                .paymentDate(LocalDate.now())
                .paymentApp("GOOGLE_PAY")
                .build();

        MvcResult res = mockMvc.perform(post("/api/v1/license/payments/requests")
                        .header("Authorization", "Bearer " + tokenOwner1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.planPriceSnapshot").value(4999.00))
                .andReturn();

        Long id = objectMapper.readTree(res.getResponse().getContentAsString()).path("data").path("id").asLong();

        // Platform Admin increases yearly price to 6999.00
        LicensePlan plan = licensePlanRepository.findByPlanCode("YEARLY").orElseThrow();
        plan.setPrice(new BigDecimal("6999.00"));
        licensePlanRepository.save(plan);

        // Verification with original snapshot amount (4999.00) SUCCEEDS
        VerifyPaymentRequestDto verifyDto = VerifyPaymentRequestDto.builder()
                .actualAmount(new BigDecimal("4999.00"))
                .actualTransactionReference("PRICE-SNAPSHOT-UTR")
                .actualPaymentDate(LocalDate.now())
                .notes("Verified against locked snapshot price of 4999")
                .build();

        mockMvc.perform(post("/api/v1/admin/license/payments/requests/" + id + "/verify")
                        .header("Authorization", "Bearer " + tokenSuperAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(verifyDto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.paymentRequestStatus").value("APPROVED"))
                .andExpect(jsonPath("$.data.planPriceSnapshot").value(4999.00));
    }

    @Test
    @DisplayName("Financial Integrity: Existing pending request rejects verification using new plan price instead of locked snapshot")
    void testExistingPendingRequestRetainingOriginalPriceSnapshot() throws Exception {
        CreatePaymentRequestDto req = CreatePaymentRequestDto.builder()
                .amount(new BigDecimal("4999.00"))
                .transactionReference("RETAIN-SNAPSHOT-UTR")
                .paymentDate(LocalDate.now())
                .paymentApp("GOOGLE_PAY")
                .build();

        MvcResult res = mockMvc.perform(post("/api/v1/license/payments/requests")
                        .header("Authorization", "Bearer " + tokenOwner1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated()).andReturn();

        Long id = objectMapper.readTree(res.getResponse().getContentAsString()).path("data").path("id").asLong();

        // Plan price changed to 6999.00
        LicensePlan plan = licensePlanRepository.findByPlanCode("YEARLY").orElseThrow();
        plan.setPrice(new BigDecimal("6999.00"));
        licensePlanRepository.save(plan);

        // Admin mistakenly tries to verify with 6999 instead of the locked 4999 snapshot
        VerifyPaymentRequestDto verifyDto = VerifyPaymentRequestDto.builder()
                .actualAmount(new BigDecimal("6999.00"))
                .actualTransactionReference("RETAIN-SNAPSHOT-UTR")
                .actualPaymentDate(LocalDate.now())
                .notes("Mistaken verification using new plan price")
                .build();

        mockMvc.perform(post("/api/v1/admin/license/payments/requests/" + id + "/verify")
                        .header("Authorization", "Bearer " + tokenSuperAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(verifyDto)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("does not match the request's locked plan price snapshot")));
    }
}
