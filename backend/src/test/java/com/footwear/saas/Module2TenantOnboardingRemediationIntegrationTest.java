package com.footwear.saas;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.footwear.saas.modules.auth.dto.ResendVerificationRequest;
import com.footwear.saas.modules.auth.dto.VerifyEmailRequest;
import com.footwear.saas.modules.auth.entity.EmailVerificationToken;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.AuditLogRepository;
import com.footwear.saas.modules.auth.repository.EmailVerificationTokenRepository;
import com.footwear.saas.modules.auth.repository.RefreshTokenRepository;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.auth.security.AuthenticationRateLimiter;
import com.footwear.saas.modules.auth.service.EmailService;
import com.footwear.saas.modules.auth.service.LocalEmailService;
import com.footwear.saas.modules.license.repository.TenantLicenseRepository;
import com.footwear.saas.modules.tenant.dto.TenantOnboardingRequest;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import com.footwear.saas.modules.tenant.repository.TenantSettingsRepository;
import com.footwear.saas.testutil.TestAuditCleanupHelper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class Module2TenantOnboardingRemediationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private TenantSettingsRepository tenantSettingsRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private EmailVerificationTokenRepository emailVerificationTokenRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private TenantLicenseRepository tenantLicenseRepository;

    @Autowired
    private AuthenticationRateLimiter rateLimiter;

    @Autowired
    private EmailService emailService;

    @Autowired
    private TestAuditCleanupHelper testAuditCleanupHelper;

    private LocalEmailService localEmailService;

    private static final List<String> CLEANUP_TENANTS = List.of(
            "sole-dyn", "volt-sneakers", "apex-kicks", "rl-tenant-0", "rl-tenant-1",
            "rl-tenant-2", "rl-tenant-3", "rl-tenant-4", "rl-tenant-5", "valid-kicks-99",
            "kicks-delivery-fail"
    );

    @BeforeEach
    void setUp() {
        if (emailService instanceof LocalEmailService les) {
            localEmailService = les;
            localEmailService.clearDispatches();
        }
        rateLimiter.resetAll();
        cleanupTestData();
    }

    @AfterEach
    void tearDown() {
        rateLimiter.resetAll();
        cleanupTestData();
    }

    private void cleanupTestData() {
        for (String tenantId : CLEANUP_TENANTS) {
            try {
                testAuditCleanupHelper.deleteAuditLogsByTenantId(tenantId);
                List<User> users = userRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);
                emailVerificationTokenRepository.deleteAll();
                refreshTokenRepository.deleteAll();
                userRepository.deleteAll(users);
                tenantLicenseRepository.deleteByTenantId(tenantId);
                tenantSettingsRepository.deleteById(tenantId);
                tenantRepository.deleteById(tenantId);
            } catch (Exception ignored) {
            }
        }
    }

    // =========================================================================
    // FIX 1 – ISS-ONB-01: Email Verification Integration
    // =========================================================================

    @Test
    @DisplayName("ISS-ONB-01: Newly onboarded shop owner has email_verified=false and receives verification email")
    void testOnboardTenantEmailVerificationIntegration() throws Exception {
        TenantOnboardingRequest request = TenantOnboardingRequest.builder()
                .shopName("Sole Dynamics")
                .subdomain("sole-dyn")
                .phone("+1 555 0122")
                .email("contact@soledynamics.com")
                .city("Seattle")
                .country("USA")
                .ownerUsername("dyn_owner")
                .ownerEmail("owner@soledynamics.com")
                .ownerPassword("StrongDynPass123!")
                .ownerFirstName("Derek")
                .ownerLastName("Young")
                .build();

        mockMvc.perform(post("/api/v1/tenants/onboard")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.user.emailVerified").value(false))
                .andExpect(jsonPath("$.data.user.tenantId").value("sole-dyn"));

        // 1. Verify User state in database
        User owner = userRepository.findByTenantIdAndUsername("sole-dyn", "dyn_owner").orElseThrow();
        assertThat(owner.getEmailVerified()).isFalse();

        // 2. Verify EmailVerificationToken persisted in database
        List<EmailVerificationToken> tokens = emailVerificationTokenRepository.findAll().stream()
                .filter(t -> t.getUser().getId().equals(owner.getId()))
                .toList();
        assertThat(tokens).hasSize(1);
        EmailVerificationToken token = tokens.get(0);
        assertThat(token.getIsUsed()).isFalse();
        assertThat(token.isExpired()).isFalse();
        assertThat(token.getTokenHash()).isNotBlank();

        // 3. Verify email dispatched via LocalEmailService
        assertThat(localEmailService).isNotNull();
        var record = localEmailService.getLastDispatchedEmail("owner@soledynamics.com");
        assertThat(record).isNotNull();
        assertThat(record.subject()).contains("Verify Your Email Address");
        assertThat(record.content()).contains("Your email verification token is:");
    }

    @Test
    @DisplayName("ISS-ONB-01: Onboarded shop owner can resend verification email")
    void testOnboardTenantResendVerificationWorkflow() throws Exception {
        // 1. Onboard tenant
        TenantOnboardingRequest request = TenantOnboardingRequest.builder()
                .shopName("Volt Sneakers")
                .subdomain("volt-sneakers")
                .ownerUsername("volt_owner")
                .ownerEmail("volt@shoes.com")
                .ownerPassword("VoltPass123!")
                .build();

        mockMvc.perform(post("/api/v1/tenants/onboard")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());

        // Clear recorded dispatch
        localEmailService.clearDispatches();

        // 2. Request Resend Verification
        ResendVerificationRequest resendReq = ResendVerificationRequest.builder()
                .email("volt@shoes.com")
                .tenantId("volt-sneakers")
                .build();

        mockMvc.perform(post("/api/v1/auth/resend-verification")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(resendReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value(containsString("verification email has been sent")));

        // 3. Verify a fresh email was dispatched
        var resendRecord = localEmailService.getLastDispatchedEmail("volt@shoes.com");
        assertThat(resendRecord).isNotNull();
        assertThat(resendRecord.content()).contains("Your email verification token is:");
    }

    @Test
    @DisplayName("ISS-ONB-01: Completing email verification allows onboarded owner to access business APIs")
    void testOnboardTenantVerificationAndBusinessApiAccess() throws Exception {
        TenantOnboardingRequest request = TenantOnboardingRequest.builder()
                .shopName("Apex Kicks")
                .subdomain("apex-kicks")
                .ownerUsername("apex_boss")
                .ownerEmail("boss@apexkicks.com")
                .ownerPassword("ApexPass123!")
                .build();

        MvcResult result = mockMvc.perform(post("/api/v1/tenants/onboard")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();

        String accessToken = objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data").path("accessToken").asText();

        // Retrieve raw token from dispatched email
        var emailRecord = localEmailService.getLastDispatchedEmail("boss@apexkicks.com");
        assertThat(emailRecord).isNotNull();
        String rawToken = emailRecord.content().replace("Your email verification token is: ", "").trim();

        // Verify Email
        VerifyEmailRequest verifyReq = VerifyEmailRequest.builder()
                .token(rawToken)
                .build();

        mockMvc.perform(post("/api/v1/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(verifyReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value(containsString("successfully verified")));

        // Verify DB state
        User owner = userRepository.findByTenantIdAndUsername("apex-kicks", "apex_boss").orElseThrow();
        assertThat(owner.getEmailVerified()).isTrue();

        // Verify business API access (Tenant Profile)
        mockMvc.perform(get("/api/v1/tenant/profile")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Apex Kicks"));
    }

    @Test
    @DisplayName("ISS-ONB-01: Email delivery failure during onboarding does not rollback tenant and allows resend")
    void testOnboardTenantEmailDeliveryFailureDoesNotRollbackTenant() throws Exception {
        localEmailService.setSimulateDeliveryFailure(true);

        try {
            TenantOnboardingRequest request = TenantOnboardingRequest.builder()
                    .shopName("Kicks Delivery Fail")
                    .subdomain("kicks-delivery-fail")
                    .ownerUsername("fail_owner")
                    .ownerEmail("fail_owner@shoes.com")
                    .ownerPassword("StrongFailPass123!")
                    .build();

            // 1. Onboarding should still succeed because email dispatch is after-commit and safely handled
            mockMvc.perform(post("/api/v1/tenants/onboard")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.user.emailVerified").value(false));

            // 2. Database records are safely persisted
            assertThat(tenantRepository.existsById("kicks-delivery-fail")).isTrue();
            User owner = userRepository.findByTenantIdAndUsername("kicks-delivery-fail", "fail_owner").orElseThrow();
            assertThat(owner.getEmailVerified()).isFalse();

            // 3. Re-enable email service and verify resend functionality works
            localEmailService.setSimulateDeliveryFailure(false);
            localEmailService.clearDispatches();

            ResendVerificationRequest resendReq = ResendVerificationRequest.builder()
                    .email("fail_owner@shoes.com")
                    .tenantId("kicks-delivery-fail")
                    .build();

            mockMvc.perform(post("/api/v1/auth/resend-verification")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(resendReq)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));

            var record = localEmailService.getLastDispatchedEmail("fail_owner@shoes.com");
            assertThat(record).isNotNull();
            assertThat(record.content()).contains("Your email verification token is:");
        } finally {
            localEmailService.setSimulateDeliveryFailure(false);
        }
    }

    // =========================================================================
    // FIX 2 – ISS-ONB-02: Public Onboarding Rate Limiting
    // =========================================================================

    @Test
    @DisplayName("ISS-ONB-02: POST /api/v1/tenants/onboard enforces 5 requests per 60s rate limit (429 Too Many Requests)")
    void testOnboardingRateLimitingEnforced() throws Exception {
        rateLimiter.resetAll();

        // 5 valid calls allowed within 60s window
        for (int i = 0; i < 5; i++) {
            TenantOnboardingRequest req = TenantOnboardingRequest.builder()
                    .shopName("RL Tenant " + i)
                    .subdomain("rl-tenant-" + i)
                    .ownerUsername("rl_user_" + i)
                    .ownerEmail("rl" + i + "@test.com")
                    .ownerPassword("StrongPass123!")
                    .build();

            mockMvc.perform(post("/api/v1/tenants/onboard")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(req)))
                    .andExpect(status().isCreated());
        }

        // 6th call from same IP must be rejected with 429
        TenantOnboardingRequest blockedReq = TenantOnboardingRequest.builder()
                .shopName("RL Tenant Blocked")
                .subdomain("rl-tenant-5")
                .ownerUsername("rl_user_blocked")
                .ownerEmail("blocked@test.com")
                .ownerPassword("StrongPass123!")
                .build();

        mockMvc.perform(post("/api/v1/tenants/onboard")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(blockedReq)))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(containsString("Too many onboarding attempts")));

        // Tenant rl-tenant-5 must NOT be saved in database
        assertThat(tenantRepository.existsById("rl-tenant-5")).isFalse();
    }

    // =========================================================================
    // FIX 3 – ISS-ONB-03: Reserved Tenant Slugs
    // =========================================================================

    @Test
    @DisplayName("ISS-ONB-03: Subdomain slug matching reserved system keywords is rejected with 400 Bad Request")
    void testReservedTenantSlugsRejected() throws Exception {
        List<String> reservedSlugs = List.of(
                "admin", "api", "auth", "platform", "public", "www", "app", "system", "support",
                "ADMIN", "Public", "SYSTEM"
        );

        for (String reserved : reservedSlugs) {
            rateLimiter.resetAll();
            TenantOnboardingRequest req = TenantOnboardingRequest.builder()
                    .shopName("Reserved Test Shop")
                    .subdomain(reserved.toLowerCase())
                    .ownerUsername("reserved_owner_" + reserved.toLowerCase())
                    .ownerEmail("reserved_" + reserved.toLowerCase() + "@test.com")
                    .ownerPassword("StrongPass123!")
                    .build();

            mockMvc.perform(post("/api/v1/tenants/onboard")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(req)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.success").value(false))
                    .andExpect(jsonPath("$.message").value(containsString("reserved")));

            // Ensure no database records created
            if (!"platform".equalsIgnoreCase(reserved)) {
                assertThat(tenantRepository.existsById(reserved.toLowerCase())).isFalse();
            }
        }
    }

    // =========================================================================
    // FIX 4–6: DTO Validations & Field Lengths
    // =========================================================================

    @Test
    @DisplayName("ISS-ONB-04: Subdomain format validation rejects invalid characters")
    void testSubdomainFormatValidation() throws Exception {
        List<String> invalidSubdomains = List.of(
                "invalid_slug", "InvalidSlug", "invalid slug", "invalid@slug", "ab"
        );

        for (String invalid : invalidSubdomains) {
            rateLimiter.resetAll();
            TenantOnboardingRequest req = TenantOnboardingRequest.builder()
                    .shopName("Invalid Slug Shop")
                    .subdomain(invalid)
                    .ownerUsername("invalid_user")
                    .ownerEmail("invalid@test.com")
                    .ownerPassword("StrongPass123!")
                    .build();

            mockMvc.perform(post("/api/v1/tenants/onboard")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(req)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.success").value(false));
        }
    }

    @Test
    @DisplayName("ISS-ONB-04: DTO size constraints reject oversized fields with 400 Validation Error, avoiding 500 SQL Truncation")
    void testFieldSizeValidations() throws Exception {
        rateLimiter.resetAll();
        // Phone > 50 characters
        TenantOnboardingRequest reqOversizedPhone = TenantOnboardingRequest.builder()
                .shopName("Oversized Phone Shop")
                .subdomain("oversized-phone")
                .phone("1".repeat(55))
                .ownerUsername("phone_user")
                .ownerEmail("phone@test.com")
                .ownerPassword("StrongPass123!")
                .build();

        mockMvc.perform(post("/api/v1/tenants/onboard")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reqOversizedPhone)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.phone").value(containsString("Phone number cannot exceed 50 characters")));

        // PostalCode > 20 characters
        TenantOnboardingRequest reqOversizedPostal = TenantOnboardingRequest.builder()
                .shopName("Oversized Postal Shop")
                .subdomain("oversized-postal")
                .postalCode("P".repeat(25))
                .ownerUsername("postal_user")
                .ownerEmail("postal@test.com")
                .ownerPassword("StrongPass123!")
                .build();

        mockMvc.perform(post("/api/v1/tenants/onboard")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reqOversizedPostal)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.postalCode").value(containsString("Postal code cannot exceed 20 characters")));

        // Invalid shop email
        TenantOnboardingRequest reqInvalidEmail = TenantOnboardingRequest.builder()
                .shopName("Invalid Email Shop")
                .subdomain("invalid-email")
                .email("not-an-email")
                .ownerUsername("email_user")
                .ownerEmail("valid_owner@test.com")
                .ownerPassword("StrongPass123!")
                .build();

        mockMvc.perform(post("/api/v1/tenants/onboard")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reqInvalidEmail)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.email").value(containsString("Shop email must be a valid email address")));
    }
}
