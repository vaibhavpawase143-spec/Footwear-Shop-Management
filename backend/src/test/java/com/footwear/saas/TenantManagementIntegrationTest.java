package com.footwear.saas;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.footwear.saas.modules.auth.dto.LoginRequest;
import com.footwear.saas.modules.auth.entity.Role;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.AuditLogRepository;
import com.footwear.saas.modules.auth.repository.EmailVerificationTokenRepository;
import com.footwear.saas.modules.auth.repository.RefreshTokenRepository;
import com.footwear.saas.modules.auth.repository.RoleRepository;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.auth.security.AuthenticationRateLimiter;
import com.footwear.saas.modules.auth.security.JwtTokenProvider;
import com.footwear.saas.modules.license.repository.TenantLicenseRepository;
import com.footwear.saas.modules.tenant.dto.AcceptInvitationRequest;
import com.footwear.saas.testutil.TestAuditCleanupHelper;
import com.footwear.saas.modules.tenant.dto.InviteStaffRequest;
import com.footwear.saas.modules.tenant.dto.TenantOnboardingRequest;
import com.footwear.saas.modules.tenant.dto.UpdateTenantStatusRequest;
import com.footwear.saas.modules.tenant.entity.StaffInvitation;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.repository.StaffInvitationRepository;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import com.footwear.saas.modules.tenant.repository.TenantSettingsRepository;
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

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TenantManagementIntegrationTest {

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
    private RoleRepository roleRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private StaffInvitationRepository staffInvitationRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private TenantLicenseRepository tenantLicenseRepository;

    @Autowired
    private TestAuditCleanupHelper testAuditCleanupHelper;

    @Autowired
    private EmailVerificationTokenRepository emailVerificationTokenRepository;

    @Autowired
    private AuthenticationRateLimiter rateLimiter;

    private String superAdminToken;
    private String shopAOwnerToken;
    private String shopAStaffToken;

    @BeforeEach
    void setUp() {
        rateLimiter.resetAll();
        emailVerificationTokenRepository.deleteAll();
        staffInvitationRepository.deleteAll();
        refreshTokenRepository.deleteAll();
        userRepository.deleteAll();
        tenantSettingsRepository.deleteAll();
        testAuditCleanupHelper.deleteAuditLogsByTenantId("kicks-express");
        tenantLicenseRepository.deleteByTenantId("kicks-express");

        if (tenantRepository.existsById("kicks-express")) {
            tenantRepository.deleteById("kicks-express");
        }

        // Ensure Platform Tenant for Super Admin
        tenantRepository.findById("platform").orElseGet(() ->
                tenantRepository.save(Tenant.builder()
                        .id("platform")
                        .name("Platform Admin Global")
                        .subdomain("platform-admin")
                        .status("ACTIVE")
                        .build()));

        // Ensure Shop A Tenant
        Tenant shopA = tenantRepository.findById("shop-alpha").orElseGet(() ->
                tenantRepository.save(Tenant.builder()
                        .id("shop-alpha")
                        .name("Alpha Footwear Store")
                        .subdomain("shop-alpha")
                        .status("ACTIVE")
                        .currency("USD")
                        .timezone("UTC")
                        .build()));

        Role superAdminRole = roleRepository.findByName("ROLE_SUPER_ADMIN").orElseThrow();
        Role shopOwnerRole = roleRepository.findByName("ROLE_SHOP_OWNER").orElseThrow();
        Role staffRole = roleRepository.findByName("ROLE_STAFF").orElseThrow();

        // 1. Super Admin User
        User superAdmin = userRepository.save(User.builder()
                .tenantId("platform")
                .username("super_admin_p3")
                .email("superadmin_p3@platform.com")
                .passwordHash(passwordEncoder.encode("SecretPass123!"))
                .roles(Set.of(superAdminRole))
                .isActive(true)
                .build());
        superAdminToken = jwtTokenProvider.generateAccessToken(superAdmin);

        // 2. Shop A Owner User
        User ownerA = userRepository.save(User.builder()
                .tenantId("shop-alpha")
                .username("alpha_owner")
                .email("owner@alpha.com")
                .passwordHash(passwordEncoder.encode("OwnerPass123!"))
                .roles(Set.of(shopOwnerRole))
                .isActive(true)
                .build());
        shopAOwnerToken = jwtTokenProvider.generateAccessToken(ownerA);

        // 3. Shop A Staff User
        User staffA = userRepository.save(User.builder()
                .tenantId("shop-alpha")
                .username("alpha_staff")
                .email("staff@alpha.com")
                .passwordHash(passwordEncoder.encode("StaffPass123!"))
                .roles(Set.of(staffRole))
                .isActive(true)
                .build());
        shopAStaffToken = jwtTokenProvider.generateAccessToken(staffA);
    }

    @Test
    @DisplayName("Should onboard a new footwear shop and provision owner in a single atomic transaction")
    void testOnboardTenantSuccess() throws Exception {
        TenantOnboardingRequest request = TenantOnboardingRequest.builder()
                .shopName("Kicks Express")
                .subdomain("kicks-express")
                .phone("+1 555 0199")
                .email("contact@kicksexpress.com")
                .city("Chicago")
                .country("USA")
                .currency("USD")
                .ownerUsername("kicks_boss")
                .ownerEmail("boss@kicksexpress.com")
                .ownerPassword("StrongBossPass123!")
                .ownerFirstName("Marcus")
                .ownerLastName("Vance")
                .build();

        mockMvc.perform(post("/api/v1/tenants/onboard")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.user.tenantId").value("kicks-express"))
                .andExpect(jsonPath("$.data.user.roles[0]").value("ROLE_SHOP_OWNER"))
                .andExpect(jsonPath("$.data.user.emailVerified").value(false));

        // Verify Database State
        assertThat(tenantRepository.existsById("kicks-express")).isTrue();
        assertThat(tenantSettingsRepository.existsById("kicks-express")).isTrue();
        User savedOwner = userRepository.findByTenantIdAndUsername("kicks-express", "kicks_boss").orElseThrow();
        assertThat(savedOwner.getEmailVerified()).isFalse();

        // Verify Audit Log
        var logs = auditLogRepository.findByTenantIdOrderByCreatedAtDesc("kicks-express");
        assertThat(logs).anyMatch(l -> "TENANT_REGISTERED".equals(l.getEventType()));
    }

    @Test
    @DisplayName("Should reject duplicate tenant onboarding with already-registered subdomain")
    void testOnboardTenantDuplicateSubdomain() throws Exception {
        TenantOnboardingRequest duplicate = TenantOnboardingRequest.builder()
                .shopName("Alpha Duplicate")
                .subdomain("shop-alpha") // Already exists
                .ownerUsername("other_owner")
                .ownerEmail("other@alpha.com")
                .ownerPassword("StrongBossPass123!")
                .build();

        mockMvc.perform(post("/api/v1/tenants/onboard")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(duplicate)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("already")));
    }

    @Test
    @DisplayName("Super Admin can suspend and reactivate footwear shops")
    void testSuperAdminSuspendAndReactivateTenant() throws Exception {
        // 1. Suspend Tenant Shop Alpha
        UpdateTenantStatusRequest suspendReq = UpdateTenantStatusRequest.builder()
                .status("SUSPENDED")
                .reason("Subscription non-payment")
                .build();

        mockMvc.perform(patch("/api/v1/admin/tenants/shop-alpha/status")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(suspendReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUSPENDED"));

        Tenant tenant = tenantRepository.findById("shop-alpha").orElseThrow();
        assertThat(tenant.getStatus()).isEqualTo("SUSPENDED");

        // 2. Reactivate Tenant Shop Alpha
        UpdateTenantStatusRequest activateReq = UpdateTenantStatusRequest.builder()
                .status("ACTIVE")
                .reason("Account restored")
                .build();

        mockMvc.perform(patch("/api/v1/admin/tenants/shop-alpha/status")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(activateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));

        tenant = tenantRepository.findById("shop-alpha").orElseThrow();
        assertThat(tenant.getStatus()).isEqualTo("ACTIVE");
    }

    @Test
    @DisplayName("Suspended tenant users are blocked from logging in")
    void testSuspendedTenantLoginBlocked() throws Exception {
        // Suspend shop-alpha
        Tenant tenant = tenantRepository.findById("shop-alpha").orElseThrow();
        tenant.setStatus("SUSPENDED");
        tenantRepository.save(tenant);

        LoginRequest loginReq = LoginRequest.builder()
                .tenantId("shop-alpha")
                .usernameOrEmail("alpha_owner")
                .password("OwnerPass123!")
                .build();

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("suspended")));

        // Verify audit log captured suspended tenant access block
        var logs = auditLogRepository.findByTenantIdOrderByCreatedAtDesc("shop-alpha");
        assertThat(logs).anyMatch(l -> "SUSPENDED_TENANT_ACCESS_BLOCKED".equals(l.getEventType()));
    }

    @Test
    @DisplayName("Ongoing API requests with active JWT are blocked if tenant is suspended (403 Forbidden)")
    void testOngoingApiAccessBlockedForSuspendedTenant() throws Exception {
        // Suspend shop-alpha
        Tenant tenant = tenantRepository.findById("shop-alpha").orElseThrow();
        tenant.setStatus("SUSPENDED");
        tenantRepository.save(tenant);

        // Attempt protected request using previously generated shopAOwnerToken
        mockMvc.perform(get("/api/v1/tenant/profile")
                        .header("Authorization", "Bearer " + shopAOwnerToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("suspended")));
    }

    @Test
    @DisplayName("Non-Super Admin users are forbidden from accessing admin tenant endpoints (403 Forbidden)")
    void testNonSuperAdminForbiddenFromAdminEndpoints() throws Exception {
        mockMvc.perform(get("/api/v1/admin/tenants")
                        .header("Authorization", "Bearer " + shopAOwnerToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Staff invitation and onboarding lifecycle flow")
    void testStaffInvitationAndAcceptanceFlow() throws Exception {
        // 1. Shop Owner invites new staff member
        InviteStaffRequest inviteReq = InviteStaffRequest.builder()
                .email("newcashier@alpha.com")
                .roleName("ROLE_STAFF")
                .build();

        MvcResult inviteResult = mockMvc.perform(post("/api/v1/tenant/staff/invite")
                        .header("Authorization", "Bearer " + shopAOwnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(inviteReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.email").value("newcashier@alpha.com"))
                .andExpect(jsonPath("$.data.invitationToken").isNotEmpty())
                .andReturn();

        String rawToken = objectMapper.readTree(inviteResult.getResponse().getContentAsString())
                .path("data").path("invitationToken").asText();

        // 2. Invitee accepts invitation
        AcceptInvitationRequest acceptReq = AcceptInvitationRequest.builder()
                .token(rawToken)
                .username("cashier_jane")
                .password("JaneSecurePass123!")
                .firstName("Jane")
                .lastName("Doe")
                .build();

        mockMvc.perform(post("/api/v1/auth/invitation/accept")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(acceptReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.user.username").value("cashier_jane"))
                .andExpect(jsonPath("$.data.user.tenantId").value("shop-alpha"))
                .andExpect(jsonPath("$.data.user.roles[0]").value("ROLE_STAFF"));

        // Verify Database
        assertThat(userRepository.existsByTenantIdAndUsername("shop-alpha", "cashier_jane")).isTrue();
        StaffInvitation inv = staffInvitationRepository.findAll().stream()
                .filter(i -> i.getEmail().equals("newcashier@alpha.com"))
                .findFirst().orElseThrow();
        assertThat(inv.getStatus()).isEqualTo("ACCEPTED");
    }

    @Test
    @DisplayName("Staff cannot invite other staff members (403 Forbidden)")
    void testStaffCannotInviteStaff() throws Exception {
        InviteStaffRequest inviteReq = InviteStaffRequest.builder()
                .email("illegal@alpha.com")
                .roleName("ROLE_STAFF")
                .build();

        mockMvc.perform(post("/api/v1/tenant/staff/invite")
                        .header("Authorization", "Bearer " + shopAStaffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(inviteReq)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Super Admin can view platform metrics")
    void testSuperAdminMetrics() throws Exception {
        mockMvc.perform(get("/api/v1/admin/metrics")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalTenants").isNumber())
                .andExpect(jsonPath("$.data.activeTenants").isNumber())
                .andExpect(jsonPath("$.data.totalUsers").isNumber());
    }
}
