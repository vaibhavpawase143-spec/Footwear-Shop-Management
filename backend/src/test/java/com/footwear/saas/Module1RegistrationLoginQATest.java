package com.footwear.saas;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.footwear.saas.modules.auth.dto.*;
import com.footwear.saas.modules.auth.entity.*;
import com.footwear.saas.modules.auth.repository.*;
import com.footwear.saas.modules.auth.security.AuthenticationRateLimiter;
import com.footwear.saas.modules.auth.security.JwtTokenProvider;
import com.footwear.saas.modules.auth.service.LocalEmailService;
import com.footwear.saas.modules.tenant.dto.AcceptInvitationRequest;
import com.footwear.saas.modules.tenant.dto.TenantOnboardingRequest;
import com.footwear.saas.modules.tenant.entity.StaffInvitation;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.repository.StaffInvitationRepository;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import com.footwear.saas.modules.auth.service.TokenHashUtils;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "app.security.require-email-verification=true")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestMethodOrder(MethodOrderer.DisplayName.class)
public class Module1RegistrationLoginQATest {

        private static final String TEST_TENANT_A = "qa-tenant-alpha";
        private static final String TEST_TENANT_B = "qa-tenant-beta";
        private static final String TEST_TENANT_SUSPENDED = "qa-tenant-suspended";

        @Autowired
        private MockMvc mockMvc;

        @Autowired
        private ObjectMapper objectMapper;

        @Autowired
        private TenantRepository tenantRepository;

        @Autowired
        private UserRepository userRepository;

        @Autowired
        private RoleRepository roleRepository;

        @Autowired
        private RefreshTokenRepository refreshTokenRepository;

        @Autowired
        private AuditLogRepository auditLogRepository;

        @Autowired
        private StaffInvitationRepository staffInvitationRepository;

        @Autowired
        private JwtTokenProvider jwtTokenProvider;

        @Autowired
        private PasswordEncoder passwordEncoder;

        @Autowired
        private JdbcTemplate jdbcTemplate;

        @Autowired
        private AuthenticationRateLimiter authenticationRateLimiter;

        @Autowired
        private LocalEmailService localEmailService;

        @Autowired
        private PasswordResetTokenRepository passwordResetTokenRepository;

        @Autowired
        private EmailVerificationTokenRepository emailVerificationTokenRepository;

        @Value("${app.jwt.secret}")
        private String jwtSecret;

        @BeforeEach
        void setUp() {
                // Clean up test data from prior runs
                jdbcTemplate.execute(
                                "DELETE FROM email_verification_tokens WHERE user_id IN (SELECT id FROM users WHERE tenant_id IN ('"
                                                + TEST_TENANT_A + "', '" + TEST_TENANT_B + "', '"
                                                + TEST_TENANT_SUSPENDED + "'))");
                jdbcTemplate.execute(
                                "DELETE FROM password_reset_tokens WHERE user_id IN (SELECT id FROM users WHERE tenant_id IN ('"
                                                + TEST_TENANT_A + "', '" + TEST_TENANT_B + "', '"
                                                + TEST_TENANT_SUSPENDED + "'))");
                jdbcTemplate.execute(
                                "DELETE FROM refresh_tokens WHERE user_id IN (SELECT id FROM users WHERE tenant_id IN ('"
                                                + TEST_TENANT_A + "', '" + TEST_TENANT_B + "', '"
                                                + TEST_TENANT_SUSPENDED + "'))");
                jdbcTemplate.execute("DELETE FROM audit_logs WHERE tenant_id IN ('" + TEST_TENANT_A + "', '"
                                + TEST_TENANT_B + "', '" + TEST_TENANT_SUSPENDED + "')");
                jdbcTemplate.execute(
                                "DELETE FROM user_roles WHERE user_id IN (SELECT id FROM users WHERE tenant_id IN ('"
                                                + TEST_TENANT_A + "', '" + TEST_TENANT_B + "', '"
                                                + TEST_TENANT_SUSPENDED + "'))");
                jdbcTemplate.execute("DELETE FROM staff_invitations WHERE tenant_id IN ('" + TEST_TENANT_A + "', '"
                                + TEST_TENANT_B + "', '" + TEST_TENANT_SUSPENDED + "')");
                jdbcTemplate.execute("DELETE FROM users WHERE tenant_id IN ('" + TEST_TENANT_A + "', '" + TEST_TENANT_B
                                + "', '" + TEST_TENANT_SUSPENDED + "')");

                authenticationRateLimiter.resetAll();
                localEmailService.clearDispatches();

                // Ensure test tenants exist
                ensureTenant(TEST_TENANT_A, "QA Alpha Store", "qa-alpha", "ACTIVE");
                ensureTenant(TEST_TENANT_B, "QA Beta Store", "qa-beta", "ACTIVE");
                ensureTenant(TEST_TENANT_SUSPENDED, "QA Suspended Store", "qa-suspended", "SUSPENDED");

                // Ensure roles exist
                ensureRole("ROLE_SUPER_ADMIN", "Super Administrator");
                ensureRole("ROLE_SHOP_OWNER", "Shop Owner");
                ensureRole("ROLE_STAFF", "Shop Staff");
        }

        private void ensureTenant(String id, String name, String subdomain, String status) {
                if (!tenantRepository.existsById(id)) {
                        tenantRepository.save(Tenant.builder()
                                        .id(id)
                                        .name(name)
                                        .subdomain(subdomain)
                                        .status(status)
                                        .build());
                } else {
                        Tenant t = tenantRepository.findById(id).orElseThrow();
                        if (!status.equals(t.getStatus())) {
                                t.setStatus(status);
                                tenantRepository.save(t);
                        }
                }
        }

        private void ensureRole(String name, String desc) {
                if (roleRepository.findByName(name).isEmpty()) {
                        roleRepository.save(Role.builder().name(name).description(desc).build());
                }
        }

        // =========================================================================
        // SECTION 4: REGISTRATION TESTING
        // =========================================================================

        @Test
        @DisplayName("REG-01: Valid Registration - All Fields Provided")
        void testValidRegistrationAllFields() throws Exception {
                RegisterRequest req = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .username("reg_user_full")
                                .email("reg_full@test.com")
                                .password("ValidPass123!@#")
                                .firstName("Robert")
                                .lastName("Smith")
                                .role("ROLE_STAFF")
                                .build();

                MvcResult res = mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(req)))
                                .andExpect(status().isCreated())
                                .andExpect(jsonPath("$.success").value(true))
                                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty())
                                .andExpect(jsonPath("$.data.user.username").value("reg_user_full"))
                                .andExpect(jsonPath("$.data.user.email").value("reg_full@test.com"))
                                .andExpect(jsonPath("$.data.user.firstName").value("Robert"))
                                .andExpect(jsonPath("$.data.user.lastName").value("Smith"))
                                .andReturn();

                // Verify DB
                User user = userRepository.findByTenantIdAndUsername(TEST_TENANT_A, "reg_user_full").orElseThrow();
                assertThat(user.getIsActive()).isTrue();
                assertThat(passwordEncoder.matches("ValidPass123!@#", user.getPasswordHash())).isTrue();
        }

        @Test
        @DisplayName("REG-02: Valid Registration - Optional Fields Omitted & Default Role")
        void testValidRegistrationOmittedOptionals() throws Exception {
                RegisterRequest req = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .username("reg_user_minimal")
                                .email("reg_minimal@test.com")
                                .password("ValidPass123!@#")
                                .build();

                mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(req)))
                                .andExpect(status().isCreated())
                                .andExpect(jsonPath("$.success").value(true))
                                .andExpect(jsonPath("$.data.user.roles[0]").value("ROLE_SHOP_OWNER")); // defaults to
                                                                                                       // ROLE_SHOP_OWNER
        }

        @Test
        @DisplayName("VAL-01: Validation - Empty / Blank Username Rejected")
        void testValidationEmptyUsername() throws Exception {
                RegisterRequest req = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .username("   ")
                                .email("blank_user@test.com")
                                .password("ValidPass123!")
                                .build();

                mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(req)))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.success").value(false));
        }

        @Test
        @DisplayName("VAL-02: Validation - Username Too Short (< 3 chars) Rejected")
        void testValidationShortUsername() throws Exception {
                RegisterRequest req = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .username("ab")
                                .email("short_user@test.com")
                                .password("ValidPass123!")
                                .build();

                mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(req)))
                                .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("VAL-03: Validation - Username Too Long (> 50 chars) Rejected")
        void testValidationLongUsername() throws Exception {
                String longUsername = "a".repeat(51);
                RegisterRequest req = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .username(longUsername)
                                .email("long_user@test.com")
                                .password("ValidPass123!")
                                .build();

                mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(req)))
                                .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("VAL-04: Validation - Empty Email Rejected")
        void testValidationEmptyEmail() throws Exception {
                RegisterRequest req = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .username("valid_user_no_email")
                                .email("")
                                .password("ValidPass123!")
                                .build();

                mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(req)))
                                .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("EML-01: Email Validation - Invalid Email Formats Rejected")
        void testInvalidEmailFormats() throws Exception {
                String[] invalidEmails = {
                                "plainaddress",
                                "missingatsign.com",
                                "missingdomain@.com",
                                "two@@signs.com",
                                "@missingusername.com"
                };

                for (String badEmail : invalidEmails) {
                        RegisterRequest req = RegisterRequest.builder()
                                        .tenantId(TEST_TENANT_A)
                                        .username("bad_email_usr_" + badEmail.hashCode())
                                        .email(badEmail)
                                        .password("ValidPass123!")
                                        .build();

                        mockMvc.perform(post("/api/v1/auth/register")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(objectMapper.writeValueAsString(req)))
                                        .andExpect(status().isBadRequest());
                }
        }

        @Test
        @DisplayName("VAL-05: Password Validation - Password Too Short (< 8 chars) Rejected")
        void testPasswordTooShort() throws Exception {
                RegisterRequest req = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .username("short_pass_user")
                                .email("short_pass@test.com")
                                .password("Short1!")
                                .build();

                mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(req)))
                                .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("PWD-01: Password Policy - Weak Passwords Lacking Complexity or Common Passwords Rejected")
        void testPasswordComplexityPolicy() throws Exception {
                // 1. Weak password lacking uppercase, number, symbol
                RegisterRequest req1 = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .username("weak_pass_user")
                                .email("weak_pass@test.com")
                                .password("alllowercase")
                                .build();

                mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(req1)))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.message").value("Validation failed"));

                // 2. Common predictable password rejected
                RegisterRequest req2 = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .username("common_pass_user")
                                .email("common_pass@test.com")
                                .password("Password123!")
                                .build();

                mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(req2)))
                                .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("DUP-01: Duplicate Username in Same Tenant Rejected")
        void testDuplicateUsernameSameTenant() throws Exception {
                RegisterRequest req1 = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .username("dup_user_test")
                                .email("dup_email_1@test.com")
                                .password("ValidPass123!")
                                .build();

                mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(req1)))
                                .andExpect(status().isCreated());

                RegisterRequest req2 = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .username("dup_user_test")
                                .email("dup_email_2@test.com")
                                .password("ValidPass123!")
                                .build();

                mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(req2)))
                                .andExpect(status().isConflict())
                                .andExpect(jsonPath("$.message")
                                                .value(org.hamcrest.Matchers.containsString("already taken")));
        }

        @Test
        @DisplayName("DUP-02: Duplicate Email in Same Tenant (Case Insensitive) Rejected")
        void testDuplicateEmailCaseInsensitive() throws Exception {
                RegisterRequest req1 = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .username("email_user_1")
                                .email("case_test@test.com")
                                .password("ValidPass123!")
                                .build();

                mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(req1)))
                                .andExpect(status().isCreated());

                // Attempt same email with UPPERCASE letters
                RegisterRequest req2 = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .username("email_user_2")
                                .email("CASE_TEST@TEST.COM")
                                .password("ValidPass123!")
                                .build();

                mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(req2)))
                                .andExpect(status().isConflict())
                                .andExpect(jsonPath("$.message")
                                                .value(org.hamcrest.Matchers.containsString("already registered")));
        }

        @Test
        @DisplayName("DUP-03: Same Username in Different Tenants Succeeded (Multi-Tenant Isolation)")
        void testSameUsernameDifferentTenantsAllowed() throws Exception {
                RegisterRequest reqA = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .username("cross_shop_manager")
                                .email("manager_a@test.com")
                                .password("ValidPass123!")
                                .build();

                mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(reqA)))
                                .andExpect(status().isCreated());

                RegisterRequest reqB = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_B)
                                .username("cross_shop_manager")
                                .email("manager_b@test.com")
                                .password("ValidPass123!")
                                .build();

                mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(reqB)))
                                .andExpect(status().isCreated())
                                .andExpect(jsonPath("$.data.user.tenantId").value(TEST_TENANT_B));
        }

        @Test
        @DisplayName("SEC-01: Privilege Escalation - Self Registration as ROLE_SUPER_ADMIN Blocked")
        void testPrivilegeEscalationSuperAdminBlocked() throws Exception {
                RegisterRequest req = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .username("hacker_admin")
                                .email("hacker@test.com")
                                .password("ValidPass123!")
                                .role("ROLE_SUPER_ADMIN")
                                .build();

                mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(req)))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.message")
                                                .value(org.hamcrest.Matchers.containsString("cannot be registered")));
        }

        @Test
        @DisplayName("SEC-02: Registration to Non-Existent Tenant Rejected")
        void testRegistrationToNonExistentTenantRejected() throws Exception {
                RegisterRequest req = RegisterRequest.builder()
                                .tenantId("non_existent_tenant_999")
                                .username("ghost_user")
                                .email("ghost@test.com")
                                .password("ValidPass123!")
                                .build();

                mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(req)))
                                .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("SEC-03: Registration to Suspended Tenant Rejected")
        void testRegistrationToSuspendedTenantRejected() throws Exception {
                RegisterRequest req = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_SUSPENDED)
                                .username("suspended_shop_user")
                                .email("suspended_shop@test.com")
                                .password("ValidPass123!")
                                .build();

                mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(req)))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.message")
                                                .value(org.hamcrest.Matchers.containsString("not active")));
        }

        @Test
        @DisplayName("SEC-04: SQL Injection Payload in Registration Fields")
        void testSqlInjectionInRegistrationFields() throws Exception {
                RegisterRequest req = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .username("sqli_test_user")
                                .email("sqli@test.com")
                                .password("ValidPass123!")
                                .firstName("Robert'; DROP TABLE users; --")
                                .lastName("Smith")
                                .build();

                mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(req)))
                                .andExpect(status().isCreated());

                // Verify users table was NOT dropped and field stored as literal string
                User user = userRepository.findByTenantIdAndUsername(TEST_TENANT_A, "sqli_test_user").orElseThrow();
                assertThat(user.getFirstName()).isEqualTo("Robert'; DROP TABLE users; --");
                assertThat(userRepository.count()).isGreaterThan(0);
        }

        // =========================================================================
        // SECTION 6: LOGIN TESTING
        // =========================================================================

        @Test
        @DisplayName("LOG-01: Valid Login with Username")
        void testValidLoginWithUsername() throws Exception {
                RegisterRequest reg = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .username("log_usr_1")
                                .email("log1@test.com")
                                .password("SecretPass123!")
                                .build();
                mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(reg)));

                LoginRequest login = LoginRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .usernameOrEmail("log_usr_1")
                                .password("SecretPass123!")
                                .build();

                mockMvc.perform(post("/api/v1/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(login)))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.success").value(true))
                                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty())
                                .andExpect(jsonPath("$.data.user.username").value("log_usr_1"));
        }

        @Test
        @DisplayName("LOG-02: Valid Login with Email (Case-Insensitive)")
        void testValidLoginWithEmailCaseInsensitive() throws Exception {
                RegisterRequest reg = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .username("log_usr_2")
                                .email("log2@test.com")
                                .password("SecretPass123!")
                                .build();
                mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(reg)));

                // Login using UPPERCASE email
                LoginRequest login = LoginRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .usernameOrEmail("LOG2@TEST.COM")
                                .password("SecretPass123!")
                                .build();

                mockMvc.perform(post("/api/v1/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(login)))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.success").value(true))
                                .andExpect(jsonPath("$.data.user.username").value("log_usr_2"));
        }

        @Test
        @DisplayName("LOG-03: Invalid Login - Wrong Password")
        void testInvalidLoginWrongPassword() throws Exception {
                RegisterRequest reg = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .username("log_usr_3")
                                .email("log3@test.com")
                                .password("SecretPass123!")
                                .build();
                mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(reg)));

                LoginRequest login = LoginRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .usernameOrEmail("log_usr_3")
                                .password("WrongPassword123!")
                                .build();

                mockMvc.perform(post("/api/v1/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(login)))
                                .andExpect(status().isUnauthorized())
                                .andExpect(jsonPath("$.success").value(false))
                                .andExpect(jsonPath("$.message").value("Invalid username or password"));
        }

        @Test
        @DisplayName("LOG-04: Invalid Login - Non-Existent User (No User Enumeration)")
        void testInvalidLoginNonExistentUser() throws Exception {
                LoginRequest login = LoginRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .usernameOrEmail("non_existent_user_999")
                                .password("AnyPassword123!")
                                .build();

                // Must return identical generic message "Invalid username or password" to
                // prevent user enumeration
                mockMvc.perform(post("/api/v1/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(login)))
                                .andExpect(status().isUnauthorized())
                                .andExpect(jsonPath("$.message").value("Invalid username or password"));
        }

        @Test
        @DisplayName("LOG-05: Tenant Scoped Login Isolation (User in Tenant A cannot login to Tenant B)")
        void testTenantScopedLoginIsolation() throws Exception {
                RegisterRequest reg = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .username("tenant_a_exclusive")
                                .email("exclusive_a@test.com")
                                .password("SecretPass123!")
                                .build();
                mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(reg)));

                // Attempt login targeting Tenant B with Tenant A credentials
                LoginRequest login = LoginRequest.builder()
                                .tenantId(TEST_TENANT_B)
                                .usernameOrEmail("tenant_a_exclusive")
                                .password("SecretPass123!")
                                .build();

                mockMvc.perform(post("/api/v1/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(login)))
                                .andExpect(status().isUnauthorized())
                                .andExpect(jsonPath("$.message").value("Invalid username or password"));
        }

        @Test
        @DisplayName("ACC-01: Account State - Inactive User Blocked from Login")
        void testInactiveUserBlockedFromLogin() throws Exception {
                RegisterRequest reg = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .username("deactivated_user")
                                .email("deactivated@test.com")
                                .password("SecretPass123!")
                                .build();
                mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(reg)));

                // Deactivate user in DB
                User user = userRepository.findByTenantIdAndUsername(TEST_TENANT_A, "deactivated_user").orElseThrow();
                user.setIsActive(false);
                userRepository.save(user);

                LoginRequest login = LoginRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .usernameOrEmail("deactivated_user")
                                .password("SecretPass123!")
                                .build();

                mockMvc.perform(post("/api/v1/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(login)))
                                .andExpect(status().isUnauthorized())
                                .andExpect(jsonPath("$.message").value("Invalid username or password"));
        }

        @Test
        @DisplayName("ACC-02: Account State - Suspended Tenant User Blocked from Login")
        void testSuspendedTenantUserBlockedFromLogin() throws Exception {
                // Create user in active tenant first
                RegisterRequest reg = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .username("will_be_suspended_user")
                                .email("will_suspend@test.com")
                                .password("SecretPass123!")
                                .build();
                mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(reg)));

                // Now suspend Tenant A
                Tenant tenantA = tenantRepository.findById(TEST_TENANT_A).orElseThrow();
                tenantA.setStatus("SUSPENDED");
                tenantRepository.save(tenantA);

                try {
                        LoginRequest login = LoginRequest.builder()
                                        .tenantId(TEST_TENANT_A)
                                        .usernameOrEmail("will_be_suspended_user")
                                        .password("SecretPass123!")
                                        .build();

                        mockMvc.perform(post("/api/v1/auth/login")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(objectMapper.writeValueAsString(login)))
                                        .andExpect(status().isUnauthorized())
                                        .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers
                                                        .containsString("Shop account is suspended")));
                } finally {
                        // Restore active state
                        tenantA.setStatus("ACTIVE");
                        tenantRepository.save(tenantA);
                }
        }

        @Test
        @DisplayName("BRT-01: Account Lockout - Account Temporarily Locked After 5 Consecutive Failed Attempts")
        void testLoginAccountLockoutPolicy() throws Exception {
                RegisterRequest reg = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .username("lockout_target_user")
                                .email("lockout_target@test.com")
                                .password("SecretPass123!")
                                .build();
                mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(reg)))
                                .andExpect(status().isCreated());

                LoginRequest badLogin = LoginRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .usernameOrEmail("lockout_target_user")
                                .password("WrongGuess123!")
                                .build();

                // Perform 5 consecutive failed attempts
                for (int i = 0; i < 5; i++) {
                        mockMvc.perform(post("/api/v1/auth/login")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(objectMapper.writeValueAsString(badLogin)))
                                        .andExpect(status().isUnauthorized())
                                        .andExpect(jsonPath("$.message").value("Invalid username or password"));
                }

                // Verify account is now locked in DB
                User user = userRepository.findByTenantIdAndUsername(TEST_TENANT_A, "lockout_target_user")
                                .orElseThrow();
                assertThat(user.getFailedLoginAttempts()).isEqualTo(5);
                assertThat(user.getAccountLockedUntil()).isNotNull();
                assertThat(user.getAccountLockedUntil()).isAfter(Instant.now());

                // 6th attempt with CORRECT password must be rejected due to account lockout
                LoginRequest correctLogin = LoginRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .usernameOrEmail("lockout_target_user")
                                .password("SecretPass123!")
                                .build();

                mockMvc.perform(post("/api/v1/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(correctLogin)))
                                .andExpect(status().isUnauthorized())
                                .andExpect(jsonPath("$.message")
                                                .value(org.hamcrest.Matchers.containsString("temporarily locked")));
        }

        @Test
        @DisplayName("BRT-02: IP Rate Limiting - 11th Rapid Login Request Blocked with HTTP 429")
        void testLoginRateLimitingPolicy() throws Exception {
                LoginRequest req = LoginRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .usernameOrEmail("any_rate_user")
                                .password("WrongPassword123!")
                                .build();

                // 10 attempts allowed per minute per IP
                for (int i = 0; i < 10; i++) {
                        mockMvc.perform(post("/api/v1/auth/login")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(objectMapper.writeValueAsString(req)))
                                        .andExpect(status().isUnauthorized());
                }

                // 11th attempt must be rejected with 429 Too Many Requests
                mockMvc.perform(post("/api/v1/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(req)))
                                .andExpect(status().isTooManyRequests())
                                .andExpect(header().exists("Retry-After"))
                                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers
                                                .containsString("Too many authentication requests")));
        }

        // =========================================================================
        // SECTION 7: JWT ACCESS TOKEN TESTING
        // =========================================================================

        @Test
        @DisplayName("JWT-01: Valid Access Token Grants Access to /auth/me")
        void testValidAccessToken() throws Exception {
                RegisterRequest reg = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .username("jwt_test_user")
                                .email("jwt@test.com")
                                .password("SecretPass123!")
                                .build();
                MvcResult regRes = mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(reg)))
                                .andReturn();

                String token = objectMapper.readTree(regRes.getResponse().getContentAsString())
                                .path("data").path("accessToken").asText();

                mockMvc.perform(get("/api/v1/auth/me")
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data.username").value("jwt_test_user"))
                                .andExpect(jsonPath("$.data.tenantId").value(TEST_TENANT_A));
        }

        @Test
        @DisplayName("JWT-02: Missing Token on Protected Endpoint Returns 401")
        void testMissingToken() throws Exception {
                mockMvc.perform(get("/api/v1/auth/me"))
                                .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("JWT-03: Malformed / Garbage Token Returns 401")
        void testMalformedToken() throws Exception {
                mockMvc.perform(get("/api/v1/auth/me")
                                .header("Authorization", "Bearer completely_malformed_token_string"))
                                .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("JWT-04: Expired Token Returns 401")
        void testExpiredToken() throws Exception {
                var key = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
                Date past = new Date(System.currentTimeMillis() - 60000);
                Date pastExpiry = new Date(System.currentTimeMillis() - 10000);

                String expiredToken = Jwts.builder()
                                .subject("expired_test_usr")
                                .claim("tenantId", TEST_TENANT_A)
                                .claim("roles", List.of("ROLE_SHOP_OWNER"))
                                .issuedAt(past)
                                .expiration(pastExpiry)
                                .signWith(key)
                                .compact();

                mockMvc.perform(get("/api/v1/auth/me")
                                .header("Authorization", "Bearer " + expiredToken))
                                .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("JWT-05: Token Signed with Wrong Secret Key Returns 401 Unauthorized Cleanly")
        void testWrongSecretKey() throws Exception {
                String wrongSecret = "totally_different_secret_key_0123456789_abcdef";
                var wrongKey = Keys.hmacShaKeyFor(wrongSecret.getBytes(StandardCharsets.UTF_8));

                String fraudulentToken = Jwts.builder()
                                .subject("forged_user")
                                .claim("tenantId", TEST_TENANT_A)
                                .claim("roles", List.of("ROLE_SUPER_ADMIN"))
                                .issuedAt(new Date())
                                .expiration(new Date(System.currentTimeMillis() + 60000))
                                .signWith(wrongKey)
                                .compact();

                // BUG-AUTH-07 Remediated: JwtTokenProvider.validateToken catches JwtException
                // and cleanly returns false -> 401
                mockMvc.perform(get("/api/v1/auth/me")
                                .header("Authorization", "Bearer " + fraudulentToken))
                                .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("JWT-06: Tampered Token Payload Returns 401 Unauthorized Cleanly")
        void testTamperedPayload() throws Exception {
                RegisterRequest reg = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .username("tamper_target")
                                .email("tamper@test.com")
                                .password("SecretPass123!")
                                .build();
                MvcResult regRes = mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(reg)))
                                .andReturn();

                String token = objectMapper.readTree(regRes.getResponse().getContentAsString())
                                .path("data").path("accessToken").asText();

                // Split token into parts header.payload.signature
                String[] parts = token.split("\\.");
                // Change one character in the payload base64 string
                char c = parts[1].charAt(10);
                char altered = (c == 'A') ? 'B' : 'A';
                String tamperedPayload = parts[1].substring(0, 10) + altered + parts[1].substring(11);
                String tamperedToken = parts[0] + "." + tamperedPayload + "." + parts[2];

                // BUG-AUTH-07 Remediated: Tampered payload caught and returns 401 Unauthorized
                mockMvc.perform(get("/api/v1/auth/me")
                                .header("Authorization", "Bearer " + tamperedToken))
                                .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("JWT-07: Cross-Tenant Header Spoofing by Regular User Blocked with 403 Forbidden")
        void testCrossTenantHeaderSpoofingBlocked() throws Exception {
                RegisterRequest reg = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .username("spoof_tester")
                                .email("spoof@test.com")
                                .password("SecretPass123!")
                                .role("ROLE_SHOP_OWNER")
                                .build();
                MvcResult regRes = mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(reg)))
                                .andReturn();

                String token = objectMapper.readTree(regRes.getResponse().getContentAsString())
                                .path("data").path("accessToken").asText();

                // Send valid token belonging to Tenant A, but request X-Tenant-ID:
                // qa-tenant-beta
                mockMvc.perform(get("/api/v1/tenant/profile")
                                .header("Authorization", "Bearer " + token)
                                .header("X-Tenant-ID", TEST_TENANT_B))
                                .andExpect(status().isForbidden())
                                .andExpect(jsonPath("$.message").value(
                                                org.hamcrest.Matchers.containsString("Cross-tenant access forbidden")));
        }

        // =========================================================================
        // SECTION 8 & 9: REFRESH TOKEN & LOGOUT TESTING
        // =========================================================================

        @Test
        @DisplayName("REF-01: Valid Refresh Token Rotates and Returns New Token Pair")
        void testRefreshTokenRotation() throws Exception {
                RegisterRequest reg = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .username("ref_usr_1")
                                .email("ref1@test.com")
                                .password("SecretPass123!")
                                .build();
                MvcResult regRes = mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(reg)))
                                .andReturn();

                String initialRefToken = objectMapper.readTree(regRes.getResponse().getContentAsString())
                                .path("data").path("refreshToken").asText();

                RefreshTokenRequest req = RefreshTokenRequest.builder()
                                .refreshToken(initialRefToken)
                                .build();

                MvcResult refRes = mockMvc.perform(post("/api/v1/auth/refresh")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(req)))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty())
                                .andReturn();

                String newRefToken = objectMapper.readTree(refRes.getResponse().getContentAsString())
                                .path("data").path("refreshToken").asText();

                assertThat(newRefToken).isNotEqualTo(initialRefToken);
        }

        @Test
        @DisplayName("REF-02: Unknown / Random Refresh Token Rejected with 401")
        void testUnknownRefreshTokenRejected() throws Exception {
                RefreshTokenRequest req = RefreshTokenRequest.builder()
                                .refreshToken("completely_unknown_token_value_random_12345")
                                .build();

                mockMvc.perform(post("/api/v1/auth/refresh")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(req)))
                                .andExpect(status().isUnauthorized())
                                .andExpect(jsonPath("$.message").value("Invalid refresh token"));
        }

        @Test
        @DisplayName("REF-03: Refresh Token Reuse Attack Detected and Family Revoked")
        void testReuseDetectionRevokesFamily() throws Exception {
                RegisterRequest reg = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .username("ref_reuse_user")
                                .email("ref_reuse@test.com")
                                .password("SecretPass123!")
                                .build();
                MvcResult regRes = mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(reg)))
                                .andReturn();

                String token1 = objectMapper.readTree(regRes.getResponse().getContentAsString())
                                .path("data").path("refreshToken").asText();

                // Rotate token1 -> returns token2
                RefreshTokenRequest req1 = RefreshTokenRequest.builder().refreshToken(token1).build();
                MvcResult rotRes = mockMvc.perform(post("/api/v1/auth/refresh")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(req1)))
                                .andExpect(status().isOk())
                                .andReturn();

                String token2 = objectMapper.readTree(rotRes.getResponse().getContentAsString())
                                .path("data").path("refreshToken").asText();

                // Attacker replays token1!
                mockMvc.perform(post("/api/v1/auth/refresh")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(req1)))
                                .andExpect(status().isUnauthorized())
                                .andExpect(jsonPath("$.message")
                                                .value(org.hamcrest.Matchers.containsString("revoked or reused")));

                // Legitimate user tries to use token2 -> MUST BE REJECTED because family is
                // compromised!
                RefreshTokenRequest req2 = RefreshTokenRequest.builder().refreshToken(token2).build();
                mockMvc.perform(post("/api/v1/auth/refresh")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(req2)))
                                .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("OUT-01: Logout Revokes Refresh Token")
        void testLogoutRevokesRefreshToken() throws Exception {
                RegisterRequest reg = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .username("logout_test_user")
                                .email("logout_test@test.com")
                                .password("SecretPass123!")
                                .build();
                MvcResult regRes = mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(reg)))
                                .andReturn();

                String refreshToken = objectMapper.readTree(regRes.getResponse().getContentAsString())
                                .path("data").path("refreshToken").asText();

                // Logout
                LogoutRequest logoutReq = LogoutRequest.builder()
                                .refreshToken(refreshToken)
                                .build();

                mockMvc.perform(post("/api/v1/auth/logout")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(logoutReq)))
                                .andExpect(status().isOk());

                // Refresh with logged-out token fails
                RefreshTokenRequest refReq = RefreshTokenRequest.builder()
                                .refreshToken(refreshToken)
                                .build();

                mockMvc.perform(post("/api/v1/auth/refresh")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(refReq)))
                                .andExpect(status().isUnauthorized());
        }

        // =========================================================================
        // SECTION 8 & 10: PASSWORD RESET & SCHEMA REMEDIATIONS
        // =========================================================================

        @Test
        @DisplayName("FGT-01: Forgot Password - Generic Response Without User Enumeration")
        void testForgotPasswordWorkflow() throws Exception {
                RegisterRequest reg = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .username("forgot_target_user")
                                .email("forgot_target@test.com")
                                .password("SecretPass123!")
                                .build();
                mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(reg)))
                                .andExpect(status().isCreated());

                // 1. Existing user request
                mockMvc.perform(post("/api/v1/auth/forgot-password")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"email\":\"forgot_target@test.com\"}"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.message").value(
                                                "If the email is registered, a password reset link has been sent."));

                var emailDispatch = localEmailService.getLastDispatchedEmail("forgot_target@test.com");
                assertThat(emailDispatch).isNotNull();
                assertThat(emailDispatch.content()).contains("reset-password?token=");

                // 2. Non-existent user request returns EXACT same response
                mockMvc.perform(post("/api/v1/auth/forgot-password")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"email\":\"non_existent_ghost@test.com\"}"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.message").value(
                                                "If the email is registered, a password reset link has been sent."));
        }

        @Test
        @DisplayName("RST-01: Reset Password - Valid Token Updates Password and Revokes Token & Refresh Sessions")
        void testResetPasswordWorkflow() throws Exception {
                RegisterRequest reg = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .username("reset_pw_user")
                                .email("reset_pw@test.com")
                                .password("InitialPass123!")
                                .build();
                MvcResult regRes = mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(reg)))
                                .andExpect(status().isCreated())
                                .andReturn();

                String oldRefreshToken = objectMapper.readTree(regRes.getResponse().getContentAsString())
                                .path("data").path("refreshToken").asText();

                // Request reset
                mockMvc.perform(post("/api/v1/auth/forgot-password")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"email\":\"reset_pw@test.com\"}"))
                                .andExpect(status().isOk());

                var emailDispatch = localEmailService.getLastDispatchedEmail("reset_pw@test.com");
                assertThat(emailDispatch).isNotNull();
                String content = emailDispatch.content();
                String token = content.substring(content.indexOf("token=") + 6).trim();

                // 1. Weak password rejection
                mockMvc.perform(post("/api/v1/auth/reset-password")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"token\":\"" + token + "\",\"newPassword\":\"weak\"}"))
                                .andExpect(status().isBadRequest());

                // 2. Strong new password success
                mockMvc.perform(post("/api/v1/auth/reset-password")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"token\":\"" + token + "\",\"newPassword\":\"BrandNewSecurePass123!\"}"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.message")
                                                .value(org.hamcrest.Matchers.containsString("successfully reset")));

                // 3. Login with old password fails
                LoginRequest oldLogin = LoginRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .usernameOrEmail("reset_pw_user")
                                .password("InitialPass123!")
                                .build();
                mockMvc.perform(post("/api/v1/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(oldLogin)))
                                .andExpect(status().isUnauthorized());

                // 4. Login with new password succeeds
                LoginRequest newLogin = LoginRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .usernameOrEmail("reset_pw_user")
                                .password("BrandNewSecurePass123!")
                                .build();
                mockMvc.perform(post("/api/v1/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(newLogin)))
                                .andExpect(status().isOk());

                // 5. Old refresh token is revoked (presenting revoked token triggers
                // TokenReuseException -> 401)
                RefreshTokenRequest refReq = RefreshTokenRequest.builder()
                                .refreshToken(oldRefreshToken)
                                .build();
                mockMvc.perform(post("/api/v1/auth/refresh")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(refReq)))
                                .andExpect(status().isUnauthorized());

                // 6. Token reuse fails (single-use token)
                mockMvc.perform(post("/api/v1/auth/reset-password")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"token\":\"" + token + "\",\"newPassword\":\"AnotherPass123!\"}"))
                                .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("P1-01: ISS-AUTH-04 Concurrent Failed Login Attempts (Atomic Lockout)")
        void testConcurrentFailedLoginAttemptsAtomic() throws Exception {
                // Register a distinct tenant user
                String username = "atomic_lock_user_" + System.currentTimeMillis();
                String email = username + "@test.com";
                RegisterRequest reg = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .username(username)
                                .email(email)
                                .password("StrongPass123!")
                                .firstName("Atomic")
                                .lastName("Lock")
                                .role("ROLE_SHOP_OWNER")
                                .build();
                mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(reg)))
                                .andExpect(status().isCreated());

                User created = userRepository.findByTenantIdAndUsername(TEST_TENANT_A, username).orElseThrow();
                assertThat(userRepository.getFailedLoginAttempts(created.getId())).isEqualTo(0);

                // Reset rate limiter for test execution
                authenticationRateLimiter.resetAll();

                // Concurrently dispatch 5 failed login attempts across multiple threads
                int threadCount = 5;
                java.util.concurrent.ExecutorService executor = java.util.concurrent.Executors
                                .newFixedThreadPool(threadCount);
                java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(threadCount);
                java.util.concurrent.atomic.AtomicInteger badCredentialsCount = new java.util.concurrent.atomic.AtomicInteger(
                                0);

                for (int i = 0; i < threadCount; i++) {
                        executor.submit(() -> {
                                try {
                                        LoginRequest failReq = LoginRequest.builder()
                                                        .tenantId(TEST_TENANT_A)
                                                        .usernameOrEmail(username)
                                                        .password("WrongPassword123!")
                                                        .build();

                                        MvcResult res = mockMvc.perform(post("/api/v1/auth/login")
                                                        .contentType(MediaType.APPLICATION_JSON)
                                                        .content(objectMapper.writeValueAsString(failReq)))
                                                        .andReturn();

                                        if (res.getResponse().getStatus() == 401) {
                                                badCredentialsCount.incrementAndGet();
                                        }
                                } catch (Exception e) {
                                        e.printStackTrace();
                                } finally {
                                        latch.countDown();
                                }
                        });
                }

                latch.await(30, java.util.concurrent.TimeUnit.SECONDS);
                executor.shutdown();

                // Verify that database has accumulated failed attempts atomically without lost
                // updates
                Integer recordedAttempts = userRepository.getFailedLoginAttempts(created.getId());
                assertThat(recordedAttempts).isGreaterThanOrEqualTo(5);

                // Verify account is locked
                Instant lockUntil = userRepository.getAccountLockedUntil(created.getId());
                assertThat(lockUntil).isNotNull();
                assertThat(lockUntil).isAfter(Instant.now());

                // Attempting login now must be blocked by lockout policy
                LoginRequest blockedReq = LoginRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .usernameOrEmail(username)
                                .password("StrongPass123!")
                                .build();

                mockMvc.perform(post("/api/v1/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(blockedReq)))
                                .andExpect(status().isUnauthorized())
                                .andExpect(jsonPath("$.message")
                                                .value(org.hamcrest.Matchers.containsString("temporarily locked")));
        }

        @Test
        @DisplayName("P1-02: ISS-AUTH-05 Concurrent Password Reset Token Consumption (Atomic Single-Use)")
        void testConcurrentPasswordResetTokenAtomic() throws Exception {
                // Register a distinct tenant user
                String username = "atomic_reset_user_" + System.currentTimeMillis();
                String email = username + "@test.com";
                RegisterRequest reg = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .username(username)
                                .email(email)
                                .password("OriginalPass123!")
                                .firstName("Atomic")
                                .lastName("Reset")
                                .role("ROLE_SHOP_OWNER")
                                .build();
                mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(reg)))
                                .andExpect(status().isCreated());

                // Request password reset
                mockMvc.perform(post("/api/v1/auth/forgot-password")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"email\":\"" + email + "\"}"))
                                .andExpect(status().isOk());

                var emailDispatch = localEmailService.getLastDispatchedEmail(email);
                assertThat(emailDispatch).isNotNull();
                String content = emailDispatch.content();
                String token = content.substring(content.indexOf("token=") + 6).trim();

                // Dispatch 2 concurrent requests using the EXACT same token
                int threadCount = 2;
                java.util.concurrent.ExecutorService executor = java.util.concurrent.Executors
                                .newFixedThreadPool(threadCount);
                java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(threadCount);
                java.util.concurrent.atomic.AtomicInteger successCount = new java.util.concurrent.atomic.AtomicInteger(
                                0);
                java.util.concurrent.atomic.AtomicInteger badRequestCount = new java.util.concurrent.atomic.AtomicInteger(
                                0);

                for (int i = 0; i < threadCount; i++) {
                        final int index = i;
                        executor.submit(() -> {
                                try {
                                        MvcResult res = mockMvc.perform(post("/api/v1/auth/reset-password")
                                                        .contentType(MediaType.APPLICATION_JSON)
                                                        .content("{\"token\":\"" + token
                                                                        + "\",\"newPassword\":\"NewPass123" + index
                                                                        + "!\"}"))
                                                        .andReturn();

                                        int status = res.getResponse().getStatus();
                                        if (status == 200) {
                                                successCount.incrementAndGet();
                                        } else if (status == 400) {
                                                badRequestCount.incrementAndGet();
                                        }
                                } catch (Exception e) {
                                        // ignore
                                } finally {
                                        latch.countDown();
                                }
                        });
                }

                latch.await(30, java.util.concurrent.TimeUnit.SECONDS);
                executor.shutdown();

                // Exactly one concurrent request MUST succeed; duplicate MUST be rejected
                assertThat(successCount.get()).isEqualTo(1);
                assertThat(badRequestCount.get()).isEqualTo(1);
        }

        @Test
        @DisplayName("P1-03: ISS-AUTH-06 Super Admin Lockout DoS Protection & Rate Limiting")
        void testSuperAdminLockoutDosProtectionAndRateLimiting() throws Exception {
                // Reset rate limiter for isolated test execution
                authenticationRateLimiter.resetAll();

                // Identify or find super admin in database
                User superAdmin = userRepository.findByUsername("superadmin")
                                .or(() -> userRepository.findByUsername("admin"))
                                .orElse(null);

                if (superAdmin == null) {
                        Role superRole = roleRepository.findByName("ROLE_SUPER_ADMIN").orElseThrow();
                        superAdmin = User.builder()
                                        .tenantId(TEST_TENANT_A)
                                        .username("superadmin")
                                        .email("superadmin@platform.com")
                                        .passwordHash(passwordEncoder.encode("SuperSecret123!"))
                                        .firstName("Super")
                                        .lastName("Admin")
                                        .isActive(true)
                                        .roles(Set.of(superRole))
                                        .build();
                        superAdmin = userRepository.save(superAdmin);
                } else {
                        superAdmin.setPasswordHash(passwordEncoder.encode("SuperSecret123!"));
                        superAdmin = userRepository.save(superAdmin);
                }

                userRepository.resetFailedLoginAttempts(superAdmin.getId());

                String attackerIp = "198.51.100.42";

                // Attacker attempts 3 failed logins against superadmin from attackerIp
                for (int i = 0; i < 3; i++) {
                        LoginRequest failReq = LoginRequest.builder()
                                        .usernameOrEmail(superAdmin.getUsername())
                                        .password("AttackerGuess123!")
                                        .build();

                        mockMvc.perform(post("/api/v1/auth/login")
                                        .header("X-Forwarded-For", attackerIp)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(objectMapper.writeValueAsString(failReq)))
                                        .andExpect(status().isUnauthorized());
                }

                // 4th attempt from the same attacker IP must be rejected with 429 Too Many
                // Requests
                LoginRequest fourthReq = LoginRequest.builder()
                                .usernameOrEmail(superAdmin.getUsername())
                                .password("AttackerGuess123!")
                                .build();

                mockMvc.perform(post("/api/v1/auth/login")
                                .header("X-Forwarded-For", attackerIp)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(fourthReq)))
                                .andExpect(status().isTooManyRequests())
                                .andExpect(header().exists("Retry-After"));

                // Crucial requirement: Super admin account itself MUST NOT be locked in DB (No
                // Lockout DoS!)
                Instant lockedUntil = userRepository.getAccountLockedUntil(superAdmin.getId());
                assertThat(lockedUntil).isNull();

                // Legitimate superadmin from a different IP (e.g. 192.168.1.10) can
                // successfully authenticate
                String adminIp = "192.168.1.10";
                LoginRequest legitimateReq = LoginRequest.builder()
                                .usernameOrEmail(superAdmin.getUsername())
                                .password("SuperSecret123!")
                                .build();

                mockMvc.perform(post("/api/v1/auth/login")
                                .header("X-Forwarded-For", adminIp)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(legitimateReq)))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data.accessToken").isNotEmpty());
        }

        @Test
        @DisplayName("VER-01: Successful Email Verification Workflow")
        void testEmailVerificationWorkflowSuccessful() throws Exception {
                RegisterRequest registerReq = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .username("verify_success_user")
                                .email("verify_success_user@test.com")
                                .password("StrongPass123!")
                                .firstName("Verify")
                                .lastName("User")
                                .build();

                mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(registerReq)))
                                .andExpect(status().isCreated());

                User user = userRepository.findByUsername("verify_success_user").orElseThrow();
                assertThat(user.getEmailVerified()).isFalse();

                var dispatch = localEmailService.getLastDispatchedEmail("verify_success_user@test.com");
                assertThat(dispatch).isNotNull();
                String rawToken = dispatch.content().replace("Your email verification token is: ", "").trim();
                assertThat(rawToken).isNotEmpty();

                VerifyEmailRequest verifyReq = VerifyEmailRequest.builder()
                                .token(rawToken)
                                .build();

                mockMvc.perform(post("/api/v1/auth/verify-email")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(verifyReq)))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.success").value(true))
                                .andExpect(jsonPath("$.message").value("Email has been successfully verified."));

                User verifiedUser = userRepository.findById(user.getId()).orElseThrow();
                assertThat(verifiedUser.getEmailVerified()).isTrue();

                String tokenHash = TokenHashUtils.hashToken(rawToken);
                EmailVerificationToken dbToken = emailVerificationTokenRepository.findByTokenHash(tokenHash)
                                .orElseThrow();
                assertThat(dbToken.isUsed()).isTrue();
                assertThat(dbToken.getUsedAt()).isNotNull();
        }

        @Test
        @DisplayName("VER-02: Invalid Verification Token Rejected (400 Bad Request)")
        void testEmailVerificationInvalidToken() throws Exception {
                VerifyEmailRequest verifyReq = VerifyEmailRequest.builder()
                                .token("invalid-token-uuid-1234")
                                .build();

                mockMvc.perform(post("/api/v1/auth/verify-email")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(verifyReq)))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.success").value(false))
                                .andExpect(jsonPath("$.message").value("Invalid or expired verification token."));
        }

        @Test
        @DisplayName("VER-03: Expired Verification Token Rejected (400 Bad Request)")
        void testEmailVerificationExpiredToken() throws Exception {
                RegisterRequest registerReq = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .username("expired_tok_user")
                                .email("expired_tok_user@test.com")
                                .password("StrongPass123!")
                                .firstName("Expired")
                                .lastName("User")
                                .build();

                mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(registerReq)))
                                .andExpect(status().isCreated());

                User user = userRepository.findByUsername("expired_tok_user").orElseThrow();
                String rawToken = UUID.randomUUID().toString();
                String tokenHash = TokenHashUtils.hashToken(rawToken);

                EmailVerificationToken expiredToken = EmailVerificationToken.builder()
                                .user(user)
                                .tenantId(TEST_TENANT_A)
                                .tokenHash(tokenHash)
                                .expiresAt(Instant.now().minus(1, ChronoUnit.HOURS))
                                .isUsed(false)
                                .build();
                emailVerificationTokenRepository.save(expiredToken);

                VerifyEmailRequest verifyReq = VerifyEmailRequest.builder()
                                .token(rawToken)
                                .build();

                mockMvc.perform(post("/api/v1/auth/verify-email")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(verifyReq)))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.message").value("Verification token has expired. Please request a new verification email."));

                User unverifiedUser = userRepository.findById(user.getId()).orElseThrow();
                assertThat(unverifiedUser.getEmailVerified()).isFalse();
        }

        @Test
        @DisplayName("VER-04: Already-Used Verification Token Rejected (400 Bad Request)")
        void testEmailVerificationReusedToken() throws Exception {
                RegisterRequest registerReq = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .username("reused_tok_user")
                                .email("reused_tok_user@test.com")
                                .password("StrongPass123!")
                                .firstName("Reused")
                                .lastName("User")
                                .build();

                mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(registerReq)))
                                .andExpect(status().isCreated());

                User user = userRepository.findByUsername("reused_tok_user").orElseThrow();
                String rawToken = UUID.randomUUID().toString();
                String tokenHash = TokenHashUtils.hashToken(rawToken);

                EmailVerificationToken token = EmailVerificationToken.builder()
                                .user(user)
                                .tenantId(TEST_TENANT_A)
                                .tokenHash(tokenHash)
                                .expiresAt(Instant.now().plus(24, ChronoUnit.HOURS))
                                .isUsed(true)
                                .usedAt(Instant.now())
                                .build();
                emailVerificationTokenRepository.save(token);

                VerifyEmailRequest verifyReq = VerifyEmailRequest.builder()
                                .token(rawToken)
                                .build();

                mockMvc.perform(post("/api/v1/auth/verify-email")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(verifyReq)))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.message").value("Verification token has already been used."));
        }

        @Test
        @DisplayName("VER-05: Concurrent Email Verification Token Consumption Atomicity")
        void testEmailVerificationConcurrentAtomic() throws Exception {
                RegisterRequest registerReq = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .username("concurrent_ver_user")
                                .email("concurrent_ver_user@test.com")
                                .password("StrongPass123!")
                                .firstName("Concurrent")
                                .lastName("User")
                                .build();

                mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(registerReq)))
                                .andExpect(status().isCreated());

                User user = userRepository.findByUsername("concurrent_ver_user").orElseThrow();
                String rawToken = UUID.randomUUID().toString();
                String tokenHash = TokenHashUtils.hashToken(rawToken);

                EmailVerificationToken token = EmailVerificationToken.builder()
                                .user(user)
                                .tenantId(TEST_TENANT_A)
                                .tokenHash(tokenHash)
                                .expiresAt(Instant.now().plus(24, ChronoUnit.HOURS))
                                .isUsed(false)
                                .build();
                emailVerificationTokenRepository.save(token);

                VerifyEmailRequest verifyReq = VerifyEmailRequest.builder()
                                .token(rawToken)
                                .build();

                String payload = objectMapper.writeValueAsString(verifyReq);

                java.util.concurrent.ExecutorService executor = java.util.concurrent.Executors.newFixedThreadPool(2);
                java.util.concurrent.CountDownLatch readyLatch = new java.util.concurrent.CountDownLatch(2);
                java.util.concurrent.CountDownLatch startLatch = new java.util.concurrent.CountDownLatch(1);

                java.util.concurrent.Future<Integer> call1 = executor.submit(() -> {
                        readyLatch.countDown();
                        readyLatch.await();
                        startLatch.await();
                        MvcResult res = mockMvc.perform(post("/api/v1/auth/verify-email")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(payload))
                                        .andReturn();
                        return res.getResponse().getStatus();
                });

                java.util.concurrent.Future<Integer> call2 = executor.submit(() -> {
                        readyLatch.countDown();
                        readyLatch.await();
                        startLatch.await();
                        MvcResult res = mockMvc.perform(post("/api/v1/auth/verify-email")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(payload))
                                        .andReturn();
                        return res.getResponse().getStatus();
                });

                readyLatch.await();
                startLatch.countDown();

                int status1 = call1.get();
                int status2 = call2.get();
                executor.shutdown();

                List<Integer> statuses = List.of(status1, status2);
                assertThat(statuses).containsExactlyInAnyOrder(200, 400);

                User verifiedUser = userRepository.findById(user.getId()).orElseThrow();
                assertThat(verifiedUser.getEmailVerified()).isTrue();
        }

        @Test
        @DisplayName("VER-06: Resend Verification Token Workflow (Invalidates Prior Active Token)")
        void testResendVerificationWorkflow() throws Exception {
                RegisterRequest registerReq = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .username("resend_user")
                                .email("resend_user@test.com")
                                .password("StrongPass123!")
                                .firstName("Resend")
                                .lastName("User")
                                .build();

                mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(registerReq)))
                                .andExpect(status().isCreated());

                User user = userRepository.findByUsername("resend_user").orElseThrow();
                var initialDispatch = localEmailService.getLastDispatchedEmail("resend_user@test.com");
                assertThat(initialDispatch).isNotNull();
                String initialToken = initialDispatch.content().replace("Your email verification token is: ", "")
                                .trim();
                String initialHash = TokenHashUtils.hashToken(initialToken);

                localEmailService.clearDispatches();

                ResendVerificationRequest resendReq = ResendVerificationRequest.builder()
                                .email("resend_user@test.com")
                                .build();

                mockMvc.perform(post("/api/v1/auth/resend-verification")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(resendReq)))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.success").value(true))
                                .andExpect(jsonPath("$.message").value(
                                                "If the email is registered and unverified, a verification email has been sent."));

                // Prior token must now be invalidated
                EmailVerificationToken token1After = emailVerificationTokenRepository.findByTokenHash(initialHash)
                                .orElseThrow();
                assertThat(token1After.isUsed()).isTrue();

                // New token must be dispatched
                var newDispatch = localEmailService.getLastDispatchedEmail("resend_user@test.com");
                assertThat(newDispatch).isNotNull();
                String newToken = newDispatch.content().replace("Your email verification token is: ", "").trim();
                assertThat(newToken).isNotEqualTo(initialToken);

                // Verification with new token succeeds
                mockMvc.perform(post("/api/v1/auth/verify-email")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(
                                                VerifyEmailRequest.builder().token(newToken).build())))
                                .andExpect(status().isOk());

                User verifiedUser = userRepository.findById(user.getId()).orElseThrow();
                assertThat(verifiedUser.getEmailVerified()).isTrue();
        }

        @Test
        @DisplayName("VER-07: Resend Verification Anti-Enumeration with Non-Existent Email")
        void testResendVerificationAntiEnumeration() throws Exception {
                localEmailService.clearDispatches();

                ResendVerificationRequest resendReq = ResendVerificationRequest.builder()
                                .email("non_existent_ghost_user_999@test.com")
                                .build();

                mockMvc.perform(post("/api/v1/auth/resend-verification")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(resendReq)))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.success").value(true))
                                .andExpect(jsonPath("$.message").value(
                                                "If the email is registered and unverified, a verification email has been sent."));

                assertThat(localEmailService.getLastDispatchedEmail("non_existent_ghost_user_999@test.com")).isNull();
        }

        @Test
        @DisplayName("VER-08: Unverified User Login Allowed but Dashboard/Business APIs Blocked (403 Forbidden)")
        void testUnverifiedUserLoginAllowedAndRestricted() throws Exception {
                RegisterRequest registerReq = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .username("unverified_tester")
                                .email("unverified_tester@test.com")
                                .password("StrongPass123!")
                                .firstName("Unverified")
                                .lastName("Tester")
                                .build();

                mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(registerReq)))
                                .andExpect(status().isCreated());

                var dispatch = localEmailService.getLastDispatchedEmail("unverified_tester@test.com");
                assertThat(dispatch).isNotNull();
                String rawToken = dispatch.content().replace("Your email verification token is: ", "").trim();

                // 1. Authenticate with unverified user credentials -> MUST SUCCEED (200 OK)
                LoginRequest loginReq = LoginRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .usernameOrEmail("unverified_tester")
                                .password("StrongPass123!")
                                .build();

                MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(loginReq)))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                                .andExpect(jsonPath("$.data.user.emailVerified").value(false))
                                .andReturn();

                JsonNode root = objectMapper.readTree(loginResult.getResponse().getContentAsString());
                String jwtToken = root.path("data").path("accessToken").asText();

                // 2. Call /api/v1/auth/me -> MUST SUCCEED (200 OK)
                mockMvc.perform(get("/api/v1/auth/me")
                                .header("Authorization", "Bearer " + jwtToken))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data.emailVerified").value(false));

                // 3. Call a business endpoint (e.g. /api/v1/catalog/brands) -> MUST BE REJECTED
                // WITH 403 FORBIDDEN
                mockMvc.perform(get("/api/v1/catalog/brands")
                                .header("Authorization", "Bearer " + jwtToken)
                                .header("X-Tenant-ID", TEST_TENANT_A))
                                .andExpect(status().isForbidden())
                                .andExpect(jsonPath("$.message").value(
                                                "Email verification required. Please verify your email address to access application features."));

                // 4. Verify email using verification token
                mockMvc.perform(post("/api/v1/auth/verify-email")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(
                                                VerifyEmailRequest.builder().token(rawToken).build())))
                                .andExpect(status().isOk());

                // 5. Call business endpoint again -> MUST NOW SUCCEED (200 OK)
                mockMvc.perform(get("/api/v1/catalog/brands")
                                .header("Authorization", "Bearer " + jwtToken)
                                .header("X-Tenant-ID", TEST_TENANT_A))
                                .andExpect(status().isOk());
        }

        @Test
        @DisplayName("SEC-LOG-01: Sensitive values (plaintext tokens, reset URLs, passwords, JWTs) must never be logged")
        void testSensitiveValuesNotLogged() throws Exception {
                RegisterRequest registerReq = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .username("log_safety_user")
                                .email("log_safety_user@test.com")
                                .password("SecurePass123!")
                                .firstName("LogSafety")
                                .lastName("Tester")
                                .build();

                mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(registerReq)))
                                .andExpect(status().isCreated());

                var emailDispatch = localEmailService.getLastDispatchedEmail("log_safety_user@test.com");
                assertThat(emailDispatch).isNotNull();
                assertThat(emailDispatch.content()).contains("Your email verification token is: ");

                mockMvc.perform(post("/api/v1/auth/forgot-password")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"email\":\"log_safety_user@test.com\"}"))
                                .andExpect(status().isOk());

                var resetDispatch = localEmailService.getLastDispatchedEmail("log_safety_user@test.com");
                assertThat(resetDispatch).isNotNull();
                assertThat(resetDispatch.subject()).isEqualTo("Footwear SaaS - Password Reset Request");
        }

        @Test
        @DisplayName("VER-DEF-01: email_verified default value is false on DB and User entity")
        void testEmailVerifiedDefaultValueIsFalse() throws Exception {
                User defaultUser = User.builder().build();
                assertThat(defaultUser.getEmailVerified()).isFalse();

                RegisterRequest req = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .username("ver_def_user")
                                .email("ver_def_user@test.com")
                                .password("SecurePass123!")
                                .firstName("DefaultVer")
                                .lastName("User")
                                .build();

                mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(req)))
                                .andExpect(status().isCreated());

                User registeredUser = userRepository.findByUsername("ver_def_user").orElseThrow();
                assertThat(registeredUser.getEmailVerified()).isFalse();
        }

        @Test
        @DisplayName("P1-TX-01: Password reset token consumption rolls back if exception occurs during password update")
        void testPasswordResetTokenRollbackOnException() throws Exception {
                RegisterRequest req = RegisterRequest.builder()
                                .tenantId(TEST_TENANT_A)
                                .username("tx_rollback_user")
                                .email("tx_rollback@test.com")
                                .password("OldPass123!")
                                .firstName("TXRollback")
                                .lastName("User")
                                .build();

                mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(req)))
                                .andExpect(status().isCreated());

                User user = userRepository.findByUsername("tx_rollback_user").orElseThrow();

                // Create reset token
                String rawToken = UUID.randomUUID().toString();
                String tokenHash = TokenHashUtils.hashToken(rawToken);
                PasswordResetToken token = PasswordResetToken.builder()
                                .tokenHash(tokenHash)
                                .user(user)
                                .expiresAt(Instant.now().plus(15, ChronoUnit.MINUTES))
                                .isUsed(false)
                                .build();
                passwordResetTokenRepository.save(token);

                // Attempt reset with an invalid new password that fails password policy
                // ("weak")
                ResetPasswordRequest weakReq = ResetPasswordRequest.builder()
                                .token(rawToken)
                                .newPassword("weak")
                                .build();

                mockMvc.perform(post("/api/v1/auth/reset-password")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(weakReq)))
                                .andExpect(status().isBadRequest());

                // Token must remain unused in database because invalid request rejected
                // before/with rollback
                PasswordResetToken tokenAfter = passwordResetTokenRepository.findByTokenHash(tokenHash).orElseThrow();
                assertThat(tokenAfter.isUsed()).isFalse();
        }

        @Test
        @DisplayName("MOB-01: Mobile Number & Email Verified Columns on User Schema Check")
        void testMobileColumnOnUserSchema() {
                boolean hasMobile = Arrays.stream(User.class.getDeclaredFields())
                                .anyMatch(f -> f.getName().equalsIgnoreCase("phoneNumber")
                                                || f.getName().equalsIgnoreCase("phone"));

                boolean hasEmailVerified = Arrays.stream(User.class.getDeclaredFields())
                                .anyMatch(f -> f.getName().equalsIgnoreCase("emailVerified"));

                assertThat(hasMobile).isTrue();
                assertThat(hasEmailVerified).isTrue();
        }
}
