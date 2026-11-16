package com.footwear.saas;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.footwear.saas.modules.auth.entity.Role;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.RoleRepository;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.auth.security.JwtTokenProvider;
import com.footwear.saas.modules.auth.security.UserPrincipal;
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

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;

import javax.imageio.ImageIO;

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

    private Tenant tenant1;
    private Tenant tenant2;
    private String tokenOwner1;
    private String tokenOwner2;
    private String tokenStaff1;
    private String tokenSuperAdmin;

    @BeforeEach
    void setupTestData() {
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
            licensePlanRepository.save(p);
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

    @Test
    @DisplayName("Shop Owner can retrieve active payment instructions and plan details")
    void testGetPaymentInstructions() throws Exception {
        mockMvc.perform(get("/api/v1/license/payments/instructions")
                        .header("Authorization", "Bearer " + tokenOwner1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.upiId").isNotEmpty())
                .andExpect(jsonPath("$.data.accountHolderName").isNotEmpty())
                .andExpect(jsonPath("$.data.yearlyPrice").value(4999.00))
                .andExpect(jsonPath("$.data.canSubmitPayment").value(true));
    }

    @Test
    @DisplayName("Shop Owner can submit a valid payment request via JSON")
    void testSubmitPaymentRequestJson() throws Exception {
        CreatePaymentRequestDto req = CreatePaymentRequestDto.builder()
                .amount(new BigDecimal("4999.00"))
                .transactionReference("UTR123456789012")
                .paymentDate(LocalDate.now())
                .paymentApp("GOOGLE_PAY")
                .paymentMethod("UPI")
                .remarks("Paid via Google Pay")
                .build();

        mockMvc.perform(post("/api/v1/license/payments/requests")
                        .header("Authorization", "Bearer " + tokenOwner1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.tenantId").value("store-alpha"))
                .andExpect(jsonPath("$.data.transactionReference").value("UTR123456789012"))
                .andExpect(jsonPath("$.data.paymentRequestStatus").value("PENDING"));

        List<LicenseAuditLog> logs = licenseAuditLogRepository.findByTenantIdOrderByCreatedAtDesc("store-alpha");
        assertThat(logs).extracting(LicenseAuditLog::getAction).contains(LicenseAction.PAYMENT_SUBMITTED);
    }

    @Test
    @DisplayName("Shop Owner can submit payment request with image screenshot")
    void testSubmitPaymentRequestWithScreenshot() throws Exception {
        byte[] imageBytes = makeTestPngImage();
        MockMultipartFile file = new MockMultipartFile(
                "screenshot", "receipt.png", "image/png", imageBytes
        );

        MvcResult result = mockMvc.perform(multipart("/api/v1/license/payments/requests")
                        .file(file)
                        .param("amount", "4999.00")
                        .param("transactionReference", "UTR-SCREENSHOT-999")
                        .param("paymentDate", LocalDate.now().toString())
                        .param("paymentApp", "PHONEPE")
                        .header("Authorization", "Bearer " + tokenOwner1))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.hasScreenshot").value(true))
                .andReturn();

        String json = result.getResponse().getContentAsString();
        Long reqId = objectMapper.readTree(json).path("data").path("id").asLong();

        // Owner can access their own screenshot
        mockMvc.perform(get("/api/v1/license/payments/requests/" + reqId + "/screenshot")
                        .header("Authorization", "Bearer " + tokenOwner1))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/png"));

        // Another tenant cannot access this screenshot
        mockMvc.perform(get("/api/v1/license/payments/requests/" + reqId + "/screenshot")
                        .header("Authorization", "Bearer " + tokenOwner2))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("STAFF role cannot submit payment requests")
    void testStaffCannotSubmitPayment() throws Exception {
        CreatePaymentRequestDto req = CreatePaymentRequestDto.builder()
                .amount(new BigDecimal("4999.00"))
                .transactionReference("UTR-STAFF-BLOCK")
                .paymentDate(LocalDate.now())
                .paymentApp("PAYTM")
                .build();

        mockMvc.perform(post("/api/v1/license/payments/requests")
                        .header("Authorization", "Bearer " + tokenStaff1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Duplicate UTR references are rejected")
    void testRejectDuplicateUtr() throws Exception {
        CreatePaymentRequestDto req1 = CreatePaymentRequestDto.builder()
                .amount(new BigDecimal("4999.00"))
                .transactionReference("DUPLICATE-UTR-888")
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
                .transactionReference("DUPLICATE-UTR-888")
                .paymentDate(LocalDate.now())
                .paymentApp("PHONEPE")
                .build();

        mockMvc.perform(post("/api/v1/license/payments/requests")
                        .header("Authorization", "Bearer " + tokenOwner1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req2)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Expired tenant can still submit renewal payment request")
    void testExpiredTenantCanSubmitPayment() throws Exception {
        TenantLicense license = tenantLicenseRepository.findByTenantId("store-alpha").orElseThrow();
        license.setLicenseStatus(LicenseStatus.EXPIRED);
        tenantLicenseRepository.save(license);

        CreatePaymentRequestDto req = CreatePaymentRequestDto.builder()
                .amount(new BigDecimal("4999.00"))
                .transactionReference("EXPIRED-RENEW-111")
                .paymentDate(LocalDate.now())
                .paymentApp("BANK_TRANSFER")
                .paymentMethod("BANK_TRANSFER")
                .build();

        mockMvc.perform(post("/api/v1/license/payments/requests")
                        .header("Authorization", "Bearer " + tokenOwner1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.transactionReference").value("EXPIRED-RENEW-111"));
    }

    @Test
    @DisplayName("Super Admin can view and update platform payment config and plan price")
    void testSuperAdminUpdateConfig() throws Exception {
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

    @Test
    @DisplayName("Super Admin can verify payment, creating ledger transaction without activating license")
    void testSuperAdminVerifyPayment() throws Exception {
        CreatePaymentRequestDto req = CreatePaymentRequestDto.builder()
                .amount(new BigDecimal("4999.00"))
                .transactionReference("VERIFY-UTR-555")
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

        // Super Admin verifies payment
        VerifyPaymentRequestDto verifyDto = new VerifyPaymentRequestDto("Bank credited successfully on " + LocalDate.now());
        mockMvc.perform(post("/api/v1/admin/license/payments/requests/" + requestId + "/verify")
                        .header("Authorization", "Bearer " + tokenSuperAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(verifyDto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.paymentRequestStatus").value("APPROVED"));

        // Verify ledger transaction was inserted
        List<LicensePaymentTransaction> txList = licensePaymentTransactionRepository.findByTenantIdOrderByVerifiedAtDesc("store-alpha");
        assertThat(txList).hasSize(1);
        assertThat(txList.get(0).getTransactionReference()).isEqualTo("VERIFY-UTR-555");
        assertThat(txList.get(0).getVerificationStatus()).isEqualTo("VERIFIED");

        // Verify audit log has PAYMENT_APPROVED
        List<LicenseAuditLog> auditLogs = licenseAuditLogRepository.findByTenantIdOrderByCreatedAtDesc("store-alpha");
        assertThat(auditLogs).extracting(LicenseAuditLog::getAction).contains(LicenseAction.PAYMENT_APPROVED);

        // Strict Separation: License state must remain untouched
        TenantLicense postLicense = tenantLicenseRepository.findByTenantId("store-alpha").orElseThrow();
        assertThat(postLicense.getLicenseStatus()).isEqualTo(initialStatus);
        assertThat(postLicense.getTrialExpiresAt()).isEqualTo(initialExpiry);
        assertThat(postLicense.getPaidExpiresAt()).isNull();

        // Double verification attempt must be rejected (400 Bad Request)
        mockMvc.perform(post("/api/v1/admin/license/payments/requests/" + requestId + "/verify")
                        .header("Authorization", "Bearer " + tokenSuperAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(verifyDto)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Payment request has already been verified."));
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

        MvcResult submitRes = mockMvc.perform(post("/api/v1/license/payments/requests")
                        .header("Authorization", "Bearer " + tokenOwner1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();

        Long requestId = objectMapper.readTree(submitRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        RejectPaymentRequestDto rejectDto = new RejectPaymentRequestDto("UTR not found in bank statement");
        mockMvc.perform(post("/api/v1/admin/license/payments/requests/" + requestId + "/reject")
                        .header("Authorization", "Bearer " + tokenSuperAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(rejectDto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.paymentRequestStatus").value("REJECTED"))
                .andExpect(jsonPath("$.data.rejectionReason").value("UTR not found in bank statement"));

        List<LicenseAuditLog> auditLogs = licenseAuditLogRepository.findByTenantIdOrderByCreatedAtDesc("store-alpha");
        assertThat(auditLogs).extracting(LicenseAuditLog::getAction).contains(LicenseAction.PAYMENT_REJECTED);
    }
}
