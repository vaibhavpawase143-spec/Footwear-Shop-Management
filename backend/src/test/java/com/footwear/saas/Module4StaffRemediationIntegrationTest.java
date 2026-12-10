package com.footwear.saas;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.footwear.saas.modules.auth.dto.LoginRequest;
import com.footwear.saas.modules.auth.dto.RefreshTokenRequest;
import com.footwear.saas.modules.auth.entity.RefreshToken;
import com.footwear.saas.modules.auth.entity.Role;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.AuditLogRepository;
import com.footwear.saas.modules.auth.repository.RefreshTokenRepository;
import com.footwear.saas.modules.auth.repository.RoleRepository;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.auth.security.AuthenticationRateLimiter;
import com.footwear.saas.modules.auth.service.TokenHashUtils;
import com.footwear.saas.modules.license.entity.TenantLicense;
import com.footwear.saas.modules.license.repository.TenantLicenseRepository;
import com.footwear.saas.modules.license.service.LicenseService;
import com.footwear.saas.modules.tenant.dto.AcceptInvitationRequest;
import com.footwear.saas.modules.tenant.dto.InviteStaffRequest;
import com.footwear.saas.modules.tenant.entity.StaffInvitation;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.repository.StaffInvitationRepository;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class Module4StaffRemediationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private TenantSettingsRepository tenantSettingsRepository;

    @Autowired
    private TenantLicenseRepository tenantLicenseRepository;

    @Autowired
    private LicenseService licenseService;

    @Autowired
    private StaffInvitationRepository staffInvitationRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private AuthenticationRateLimiter rateLimiter;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private TestAuditCleanupHelper testAuditCleanupHelper;

    private static final List<String> CLEANUP_TENANTS = List.of(
            "staff-qa-t1", "staff-qa-t2", "staff-qa-t3", "staff-qa-t4", "staff-qa-t5"
    );

    @BeforeEach
    void setUp() {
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
                refreshTokenRepository.deleteAll();
                staffInvitationRepository.deleteAll();
                userRepository.deleteAll(users);
                tenantLicenseRepository.deleteByTenantId(tenantId);
                tenantSettingsRepository.deleteById(tenantId);
                tenantRepository.deleteById(tenantId);
            } catch (Exception ignored) {
            }
        }
    }

    private Tenant createTestTenant(String tenantId, String name, String status) {
        Tenant tenant = Tenant.builder()
                .id(tenantId)
                .name(name)
                .subdomain(tenantId)
                .email("owner@" + tenantId + ".com")
                .phone("9876543210")
                .address("123 Street")
                .city("Mumbai")
                .state("Maharashtra")
                .postalCode("400001")
                .country("India")
                .currency("INR")
                .timezone("Asia/Kolkata")
                .status(status)
                .build();
        tenant = tenantRepository.save(tenant);
        licenseService.initializeTrial(tenant, Instant.now());
        return tenant;
    }

    private User createTestUser(String tenantId, String username, String email, String roleName, boolean isActive, boolean emailVerified) {
        Role role = roleRepository.findByName(roleName).orElseThrow();
        User user = User.builder()
                .tenantId(tenantId)
                .username(username)
                .email(email)
                .passwordHash(passwordEncoder.encode("Password123!"))
                .firstName("Test")
                .lastName("User")
                .isActive(isActive)
                .emailVerified(emailVerified)
                .roles(new java.util.HashSet<>(Set.of(role)))
                .build();
        return userRepository.save(user);
    }

    private String loginAndGetToken(String username, String tenantId) throws Exception {
        LoginRequest req = LoginRequest.builder()
                .usernameOrEmail(username)
                .password("Password123!")
                .tenantId(tenantId)
                .build();

        MvcResult res = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode root = objectMapper.readTree(res.getResponse().getContentAsString());
        return root.path("data").path("accessToken").asText();
    }

    // =========================================================================
    // FIX 1 & 2: ISS-STF-01 & ISS-STF-02 - Staff Invitation Acceptance & Email Verification
    // =========================================================================
    @Test
    @DisplayName("ISS-STF-01 & ISS-STF-02: Staff invitation acceptance sets email_verified=true and enables API access")
    void testStaffInvitationAcceptanceSetsEmailVerifiedTrue() throws Exception {
        createTestTenant("staff-qa-t1", "Staff Store One", "ACTIVE");
        User owner = createTestUser("staff-qa-t1", "owner_t1", "owner@staff-qa-t1.com", "ROLE_SHOP_OWNER", true, true);
        String ownerToken = loginAndGetToken(owner.getUsername(), "staff-qa-t1");

        // 1. Owner invites new staff member
        InviteStaffRequest inviteReq = new InviteStaffRequest();
        inviteReq.setEmail("associate@staff-qa-t1.com");
        inviteReq.setRoleName("ROLE_STAFF");

        MvcResult inviteRes = mockMvc.perform(post("/api/v1/tenant/staff/invite")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Tenant-ID", "staff-qa-t1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(inviteReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.invitationToken").isNotEmpty())
                .andReturn();

        String rawToken = objectMapper.readTree(inviteRes.getResponse().getContentAsString())
                .path("data").path("invitationToken").asText();

        // 2. Acceptance with weak password fails validation (@ValidPassword)
        AcceptInvitationRequest invalidReq = AcceptInvitationRequest.builder()
                .token(rawToken)
                .username("associate_bob")
                .password("weak")
                .build();

        mockMvc.perform(post("/api/v1/auth/invitation/accept")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidReq)))
                .andExpect(status().isBadRequest());

        // 3. Acceptance with strong password succeeds
        AcceptInvitationRequest validReq = AcceptInvitationRequest.builder()
                .token(rawToken)
                .username("associate_bob")
                .password("ComplexPass123!")
                .firstName("Bob")
                .lastName("Builder")
                .build();

        MvcResult acceptRes = mockMvc.perform(post("/api/v1/auth/invitation/accept")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.data.user.emailVerified").value(true))
                .andExpect(jsonPath("$.data.user.isActive").value(true))
                .andReturn();

        String staffToken = objectMapper.readTree(acceptRes.getResponse().getContentAsString())
                .path("data").path("accessToken").asText();

        // 4. Verify DB entity has emailVerified = true
        User persistedStaff = userRepository.findByTenantIdAndUsername("staff-qa-t1", "associate_bob").orElseThrow();
        assertThat(persistedStaff.getEmailVerified()).isTrue();
        assertThat(persistedStaff.getIsActive()).isTrue();

        // 5. Verify staff can access protected business endpoint without email verification blockage
        mockMvc.perform(get("/api/v1/catalog/brands")
                        .header("Authorization", "Bearer " + staffToken)
                        .header("X-Tenant-ID", "staff-qa-t1"))
                .andExpect(status().isOk());
    }

    // =========================================================================
    // FIX 3: ISS-STF-03 - UserSummaryDto includes isActive field
    // =========================================================================
    @Test
    @DisplayName("ISS-STF-03: UserSummaryDto properly exposes isActive status across staff endpoints")
    void testUserSummaryDtoExposesIsActive() throws Exception {
        createTestTenant("staff-qa-t2", "Staff Store Two", "ACTIVE");
        User owner = createTestUser("staff-qa-t2", "owner_t2", "owner@staff-qa-t2.com", "ROLE_SHOP_OWNER", true, true);
        User staff = createTestUser("staff-qa-t2", "staff_t2", "staff@staff-qa-t2.com", "ROLE_STAFF", true, true);
        String ownerToken = loginAndGetToken(owner.getUsername(), "staff-qa-t2");

        // 1. List staff and verify isActive = true
        mockMvc.perform(get("/api/v1/tenant/staff")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Tenant-ID", "staff-qa-t2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.username == 'staff_t2')].isActive").value(true));

        // 2. Deactivate staff and verify response has isActive = false
        mockMvc.perform(patch("/api/v1/tenant/staff/" + staff.getId() + "/status")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Tenant-ID", "staff-qa-t2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\": false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isActive").value(false));

        // 3. Reactivate staff and verify response has isActive = true
        mockMvc.perform(patch("/api/v1/tenant/staff/" + staff.getId() + "/status")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Tenant-ID", "staff-qa-t2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\": true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isActive").value(true));
    }

    // =========================================================================
    // FIX 4: ISS-STF-04 - Rate limiting on staff invitation accept endpoint
    // =========================================================================
    @Test
    @DisplayName("ISS-STF-04: Rate limiting on POST /api/v1/auth/invitation/accept rejects 6th attempt with HTTP 429")
    void testRateLimitingOnInvitationAccept() throws Exception {
        AcceptInvitationRequest dummyReq = AcceptInvitationRequest.builder()
                .token("non-existent-token")
                .username("attacker")
                .password("Password123!")
                .build();

        String payload = objectMapper.writeValueAsString(dummyReq);

        // First 5 attempts may fail validation or return 400/404, but are allowed by rate limiter
        for (int i = 1; i <= 5; i++) {
            mockMvc.perform(post("/api/v1/auth/invitation/accept")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(result -> assertThat(result.getResponse().getStatus()).isNotEqualTo(429));
        }

        // 6th attempt within the 60s window must be blocked with HTTP 429 and Retry-After header
        mockMvc.perform(post("/api/v1/auth/invitation/accept")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.message", containsString("Too many invitation acceptance attempts")));
    }

    // =========================================================================
    // FIX 5: ISS-STF-05 - Refresh token rejects deactivated staff & suspended tenants
    // =========================================================================
    @Test
    @DisplayName("ISS-STF-05: Refresh token rejects deactivated staff and suspended tenants")
    void testRefreshTokenRejectsDeactivatedStaffAndSuspendedTenant() throws Exception {
        createTestTenant("staff-qa-t3", "Staff Store Three", "ACTIVE");
        User staff = createTestUser("staff-qa-t3", "staff_t3", "staff@staff-qa-t3.com", "ROLE_STAFF", true, true);

        // Generate refresh token directly
        String rawToken = TokenHashUtils.generateSecureToken();
        String tokenHash = TokenHashUtils.hashToken(rawToken);
        RefreshToken rt = RefreshToken.builder()
                .user(staff)
                .tokenHash(tokenHash)
                .familyId(UUID.randomUUID().toString())
                .isRevoked(false)
                .expiresAt(Instant.now().plus(7, ChronoUnit.DAYS))
                .build();
        refreshTokenRepository.save(rt);

        // Deactivate staff
        staff.setIsActive(false);
        userRepository.save(staff);

        // 1. Attempt refresh with deactivated user
        RefreshTokenRequest refreshReq = new RefreshTokenRequest();
        refreshReq.setRefreshToken(rawToken);

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(refreshReq)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message", containsString("Invalid refresh token")));

        // Reactivate staff, create new token, but suspend tenant
        staff.setIsActive(true);
        userRepository.save(staff);

        String rawToken2 = TokenHashUtils.generateSecureToken();
        String tokenHash2 = TokenHashUtils.hashToken(rawToken2);
        RefreshToken rt2 = RefreshToken.builder()
                .user(staff)
                .tokenHash(tokenHash2)
                .familyId(UUID.randomUUID().toString())
                .isRevoked(false)
                .expiresAt(Instant.now().plus(7, ChronoUnit.DAYS))
                .build();
        refreshTokenRepository.save(rt2);

        Tenant tenant = tenantRepository.findById("staff-qa-t3").orElseThrow();
        tenant.setStatus("SUSPENDED");
        tenantRepository.save(tenant);

        // 2. Attempt refresh with suspended tenant
        RefreshTokenRequest refreshReq2 = new RefreshTokenRequest();
        refreshReq2.setRefreshToken(rawToken2);

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(refreshReq2)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message", containsString("Shop account is suspended")));
    }

    // =========================================================================
    // FIX 6: ISS-STF-06 - Immediate JWT invalidation for deactivated staff in TenantFilter
    // =========================================================================
    @Test
    @DisplayName("ISS-STF-06: Deactivated staff member with valid active JWT is immediately blocked with HTTP 403")
    void testImmediateStaffDeactivationEnforcementInTenantFilter() throws Exception {
        createTestTenant("staff-qa-t4", "Staff Store Four", "ACTIVE");
        User owner = createTestUser("staff-qa-t4", "owner_t4", "owner@staff-qa-t4.com", "ROLE_SHOP_OWNER", true, true);
        User staff = createTestUser("staff-qa-t4", "staff_t4", "staff@staff-qa-t4.com", "ROLE_STAFF", true, true);

        // Staff logs in and acquires a valid 15-minute JWT accessToken
        String staffToken = loginAndGetToken(staff.getUsername(), "staff-qa-t4");

        // Staff successfully makes a request while active
        mockMvc.perform(get("/api/v1/catalog/brands")
                        .header("Authorization", "Bearer " + staffToken)
                        .header("X-Tenant-ID", "staff-qa-t4"))
                .andExpect(status().isOk());

        // Shop Owner immediately deactivates staff account in DB
        String ownerToken = loginAndGetToken(owner.getUsername(), "staff-qa-t4");
        mockMvc.perform(patch("/api/v1/tenant/staff/" + staff.getId() + "/status")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Tenant-ID", "staff-qa-t4")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\": false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isActive").value(false));

        // Staff immediately attempts another request using the same unexpired JWT
        // TenantFilter MUST intercept and block with HTTP 403 Forbidden without waiting for 15-min token expiration!
        mockMvc.perform(get("/api/v1/catalog/brands")
                        .header("Authorization", "Bearer " + staffToken)
                        .header("X-Tenant-ID", "staff-qa-t4"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message", containsString("User account is deactivated. Access denied.")));
    }

    // =========================================================================
    // FIX 7: ISS-STF-07 - Staff Role Assignment & RBAC Authorization
    // =========================================================================
    @Test
    @DisplayName("ISS-STF-07: Shop Owner can reassign staff role; staff cannot self-escalate or assign roles")
    void testStaffRoleAssignmentAndRbac() throws Exception {
        createTestTenant("staff-qa-t5", "Staff Store Five", "ACTIVE");
        User owner = createTestUser("staff-qa-t5", "owner_t5", "owner@staff-qa-t5.com", "ROLE_SHOP_OWNER", true, true);
        User staff = createTestUser("staff-qa-t5", "staff_t5", "staff@staff-qa-t5.com", "ROLE_STAFF", true, true);

        String ownerToken = loginAndGetToken(owner.getUsername(), "staff-qa-t5");
        String staffToken = loginAndGetToken(staff.getUsername(), "staff-qa-t5");

        // 1. Staff cannot assign roles (Forbidden)
        mockMvc.perform(put("/api/v1/tenant/staff/" + staff.getId() + "/role")
                        .header("Authorization", "Bearer " + staffToken)
                        .header("X-Tenant-ID", "staff-qa-t5")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roleName\": \"ROLE_SHOP_OWNER\"}"))
                .andExpect(status().isForbidden());

        // 2. Owner promotes staff to co-owner (ROLE_SHOP_OWNER)
        mockMvc.perform(put("/api/v1/tenant/staff/" + staff.getId() + "/role")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Tenant-ID", "staff-qa-t5")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roleName\": \"ROLE_SHOP_OWNER\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.roles[0]").value("ROLE_SHOP_OWNER"));

        // Verify DB reflects updated role
        User updatedStaff = userRepository.findById(staff.getId()).orElseThrow();
        assertThat(updatedStaff.getRoles().stream().anyMatch(r -> "ROLE_SHOP_OWNER".equals(r.getName()))).isTrue();

        // 3. Demote back to ROLE_STAFF
        mockMvc.perform(put("/api/v1/tenant/staff/" + staff.getId() + "/role")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Tenant-ID", "staff-qa-t5")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roleName\": \"ROLE_STAFF\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.roles[0]").value("ROLE_STAFF"));
    }
}
