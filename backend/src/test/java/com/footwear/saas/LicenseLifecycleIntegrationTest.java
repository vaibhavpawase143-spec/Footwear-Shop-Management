package com.footwear.saas;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.footwear.saas.config.TestClock;
import com.footwear.saas.config.TestClockConfig;
import com.footwear.saas.modules.auth.dto.AuthResponse;
import com.footwear.saas.modules.auth.dto.LoginRequest;
import com.footwear.saas.modules.auth.dto.LogoutRequest;
import com.footwear.saas.modules.auth.entity.Role;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.RoleRepository;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.auth.security.JwtTokenProvider;
import com.footwear.saas.modules.catalog.dto.CreateBrandRequest;
import com.footwear.saas.modules.catalog.repository.BrandRepository;
import com.footwear.saas.modules.license.dto.LicenseStatusDto;
import com.footwear.saas.modules.license.entity.LicenseAction;
import com.footwear.saas.modules.license.entity.LicenseAuditLog;
import com.footwear.saas.modules.license.entity.LicensePlan;
import com.footwear.saas.modules.license.entity.LicenseStatus;
import com.footwear.saas.modules.license.entity.TenantLicense;
import com.footwear.saas.modules.license.repository.LicenseAuditLogRepository;
import com.footwear.saas.modules.license.repository.LicensePlanRepository;
import com.footwear.saas.modules.license.repository.TenantLicenseRepository;
import com.footwear.saas.modules.license.service.LicenseService;
import com.footwear.saas.modules.tenant.dto.TenantOnboardingRequest;
import com.footwear.saas.modules.tenant.dto.TenantSettingsDto;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import com.footwear.saas.modules.tenant.service.TenantManagementService;
import com.footwear.saas.testutil.TestAuditCleanupHelper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestClockConfig.class)
public class LicenseLifecycleIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private LicenseService licenseService;

    @Autowired
    private TestClock testClock;

    @Autowired
    private TestAuditCleanupHelper testAuditCleanupHelper;

    @Autowired
    private TenantManagementService tenantManagementService;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private TenantLicenseRepository tenantLicenseRepository;

    @Autowired
    private LicensePlanRepository licensePlanRepository;

    @Autowired
    private LicenseAuditLogRepository licenseAuditLogRepository;

    @Autowired
    private BrandRepository brandRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private Tenant testTenantA;
    private Tenant testTenantB;
    private User ownerA;
    private User ownerB;
    private User superAdmin;
    private String tokenA;
    private String tokenB;
    private String superAdminToken;

    private final Instant baseTime = Instant.parse("2026-03-01T10:00:00Z");

    @BeforeEach
    void setUp() {
        // Fix clock to baseTime for deterministic, thread-isolated testing
        testClock.setFixed(baseTime);

        // Clean previous test license data via isolated test cleanup helper
        testAuditCleanupHelper.deleteAllPayments();
        testAuditCleanupHelper.deleteAllLicenseAuditLogs();
        tenantLicenseRepository.deleteAll();

        // Ensure roles exist
        Role ownerRole = roleRepository.findByName("ROLE_SHOP_OWNER").orElseGet(() ->
                roleRepository.save(Role.builder().name("ROLE_SHOP_OWNER").description("Shop Owner").build())
        );
        Role adminRole = roleRepository.findByName("ROLE_SUPER_ADMIN").orElseGet(() ->
                roleRepository.save(Role.builder().name("ROLE_SUPER_ADMIN").description("Super Admin").build())
        );

        // Setup Tenant A
        testTenantA = tenantRepository.findById("shop-trial-a").orElseGet(() ->
                tenantRepository.save(Tenant.builder()
                        .id("shop-trial-a")
                        .name("Trial Shop A")
                        .subdomain("trial-a")
                        .currency("INR")
                        .timezone("Asia/Kolkata")
                        .status("ACTIVE")
                        .build())
        );

        ownerA = userRepository.findByUsername("owner_a").orElseGet(() ->
                userRepository.save(User.builder()
                        .tenantId("shop-trial-a")
                        .username("owner_a")
                        .email("owner_a@test.com")
                        .passwordHash(passwordEncoder.encode("Password123!"))
                        .firstName("Owner")
                        .lastName("Alpha")
                        .isActive(true)
                        .roles(Set.of(ownerRole))
                        .build())
        );
        tokenA = jwtTokenProvider.generateAccessToken(ownerA);

        // Setup Tenant B
        testTenantB = tenantRepository.findById("shop-trial-b").orElseGet(() ->
                tenantRepository.save(Tenant.builder()
                        .id("shop-trial-b")
                        .name("Trial Shop B")
                        .subdomain("trial-b")
                        .currency("INR")
                        .timezone("Asia/Kolkata")
                        .status("ACTIVE")
                        .build())
        );

        ownerB = userRepository.findByUsername("owner_b").orElseGet(() ->
                userRepository.save(User.builder()
                        .tenantId("shop-trial-b")
                        .username("owner_b")
                        .email("owner_b@test.com")
                        .passwordHash(passwordEncoder.encode("Password123!"))
                        .firstName("Owner")
                        .lastName("Beta")
                        .isActive(true)
                        .roles(Set.of(ownerRole))
                        .build())
        );
        tokenB = jwtTokenProvider.generateAccessToken(ownerB);

        // Setup Super Admin
        superAdmin = userRepository.findByUsername("superadmin_lic").orElseGet(() ->
                userRepository.save(User.builder()
                        .tenantId("platform")
                        .username("superadmin_lic")
                        .email("superadmin_lic@saas.com")
                        .passwordHash(passwordEncoder.encode("SuperSecret123!"))
                        .firstName("Global")
                        .lastName("Admin")
                        .isActive(true)
                        .roles(Set.of(adminRole))
                        .build())
        );
        superAdminToken = jwtTokenProvider.generateAccessToken(superAdmin);
    }

    @AfterEach
    void tearDown() {
        // Reset thread-isolated test clock
        testClock.reset();
        testAuditCleanupHelper.deleteAllLicenseAuditLogs();
        tenantLicenseRepository.deleteAll();
        brandRepository.deleteAllByTenantId("shop-trial-a");
        brandRepository.deleteAllByTenantId("shop-trial-b");
    }

    // =========================================================================
    // 1. AUTOMATIC TRIAL INITIALIZATION ON ONBOARDING
    // =========================================================================

    @Test
    @DisplayName("1. Shop Onboarding automatically initializes 7-day Free Trial with 3-day Grace Period")
    void testOnboardingAutomaticallyInitializesTrial() {
        String uniqueSubdomain = "auto-trial-" + System.currentTimeMillis();
        TenantOnboardingRequest request = TenantOnboardingRequest.builder()
                .shopName("Automatic Trial Footwear")
                .subdomain(uniqueSubdomain)
                .ownerUsername("owner_" + uniqueSubdomain)
                .ownerEmail(uniqueSubdomain + "@shoeshop.com")
                .ownerPassword("StrongPass123!")
                .ownerFirstName("Test")
                .ownerLastName("Owner")
                .currency("INR")
                .timezone("Asia/Kolkata")
                .build();

        AuthResponse authResponse = tenantManagementService.onboardTenant(request, null);
        assertThat(authResponse).isNotNull();
        assertThat(authResponse.getUser().getTenantId()).isEqualTo(uniqueSubdomain);

        // Verify TenantLicense record
        TenantLicense license = tenantLicenseRepository.findByTenantId(uniqueSubdomain).orElse(null);
        assertThat(license).isNotNull();
        assertThat(license.getLicenseStatus()).isEqualTo(LicenseStatus.TRIAL_ACTIVE);
        assertThat(license.getTrialStartedAt()).isNotNull();
        assertThat(license.getTrialExpiresAt()).isEqualTo(license.getTrialStartedAt().plus(7, ChronoUnit.DAYS));
        assertThat(license.getGracePeriodEndsAt()).isEqualTo(license.getTrialExpiresAt().plus(3, ChronoUnit.DAYS));
        assertThat(license.getActivatedBy()).isEqualTo("SYSTEM");

        // Verify TRIAL_STARTED audit log
        List<LicenseAuditLog> auditLogs = licenseAuditLogRepository.findByTenantIdOrderByCreatedAtDesc(uniqueSubdomain);
        assertThat(auditLogs).hasSize(1);
        assertThat(auditLogs.get(0).getAction()).isEqualTo(LicenseAction.TRIAL_STARTED);
        assertThat(auditLogs.get(0).getNewStatus()).isEqualTo("TRIAL_ACTIVE");
        assertThat(auditLogs.get(0).getPerformedBy()).isEqualTo("SYSTEM");
    }

    // =========================================================================
    // 2. TRIAL ACTIVE STATE & ALLOWED OPERATIONS
    // =========================================================================

    @Test
    @DisplayName("2. Active Trial allows write operations and returns TRIAL_ACTIVE status")
    void testTrialActiveAllowsOperations() throws Exception {
        // Initialize trial for Tenant A at baseTime
        licenseService.initializeTrial(testTenantA, baseTime);

        // GET /api/v1/license/me
        mockMvc.perform(get("/api/v1/license/me")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tenantId").value("shop-trial-a"))
                .andExpect(jsonPath("$.data.licenseStatus").value("TRIAL_ACTIVE"))
                .andExpect(jsonPath("$.data.inGracePeriod").value(false))
                .andExpect(jsonPath("$.data.writeOperationsAllowed").value(true))
                .andExpect(jsonPath("$.data.remainingDays").value(7));

        // Write operation should succeed: create brand
        CreateBrandRequest brandRequest = CreateBrandRequest.builder()
                .name("Trial Test Brand " + System.currentTimeMillis())
                .code("TTB-" + System.currentTimeMillis())
                .build();

        mockMvc.perform(post("/api/v1/catalog/brands")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(brandRequest)))
                .andExpect(status().isCreated());
    }

    // =========================================================================
    // 3. TRIAL EXPIRY & TRANSITION TO GRACE PERIOD
    // =========================================================================

    @Test
    @DisplayName("3. Day 7 + 1 sec transitions to GRACE_PERIOD; writes permitted, audit logs created")
    void testBoundaryInstantTransitionToGracePeriod() throws Exception {
        TenantLicense license = licenseService.initializeTrial(testTenantA, baseTime);
        Instant trialExpiresAt = license.getTrialExpiresAt();

        // Advance clock to trialExpiresAt + 1 second (into grace period)
        Instant graceTime = trialExpiresAt.plusSeconds(1);
        testClock.setFixed(graceTime);

        // GET /api/v1/license/me triggers evaluation
        mockMvc.perform(get("/api/v1/license/me")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.licenseStatus").value("GRACE_PERIOD"))
                .andExpect(jsonPath("$.data.inGracePeriod").value(true))
                .andExpect(jsonPath("$.data.writeOperationsAllowed").value(true))
                .andExpect(jsonPath("$.data.remainingDays").value(3));

        // Write operation STILL allowed during grace period
        CreateBrandRequest brandRequest = CreateBrandRequest.builder()
                .name("Grace Period Brand " + System.currentTimeMillis())
                .code("GPB-" + System.currentTimeMillis())
                .build();

        mockMvc.perform(post("/api/v1/catalog/brands")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(brandRequest)))
                .andExpect(status().isCreated());

        // Verify audit logs contain TRIAL_EXPIRED and GRACE_PERIOD_STARTED
        List<LicenseAuditLog> logs = licenseAuditLogRepository.findByTenantIdOrderByCreatedAtDesc("shop-trial-a");
        assertThat(logs).extracting(LicenseAuditLog::getAction)
                .contains(LicenseAction.TRIAL_EXPIRED, LicenseAction.GRACE_PERIOD_STARTED);
    }

    // =========================================================================
    // 4. GRACE PERIOD EXPIRY & TRANSITION TO EXPIRED
    // =========================================================================

    @Test
    @DisplayName("4. Day 10 + 1 sec transitions to EXPIRED; protected writes BLOCKED with 403")
    void testGracePeriodExpiryAndWriteBlock() throws Exception {
        TenantLicense license = licenseService.initializeTrial(testTenantA, baseTime);
        Instant graceEndsAt = license.getGracePeriodEndsAt();

        // Advance clock past grace period
        Instant expiredTime = graceEndsAt.plusSeconds(1);
        testClock.setFixed(expiredTime);

        // GET /api/v1/license/me returns EXPIRED
        mockMvc.perform(get("/api/v1/license/me")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.licenseStatus").value("EXPIRED"))
                .andExpect(jsonPath("$.data.inGracePeriod").value(false))
                .andExpect(jsonPath("$.data.writeOperationsAllowed").value(false))
                .andExpect(jsonPath("$.data.remainingDays").value(0));

        // Protected write operation (POST /catalog/brands) MUST BE BLOCKED (403)
        CreateBrandRequest brandRequest = CreateBrandRequest.builder()
                .name("Blocked Expired Brand")
                .code("BEB-" + System.currentTimeMillis())
                .build();

        mockMvc.perform(post("/api/v1/catalog/brands")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(brandRequest)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Shop license has expired. Protected write operations are disabled. Please renew your subscription."));

        // Another protected write operation (PUT /tenant/settings) MUST BE BLOCKED (403)
        TenantSettingsDto settingsRequest = TenantSettingsDto.builder()
                .receiptHeaderMessage("Updated Header")
                .build();

        mockMvc.perform(put("/api/v1/tenant/settings")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(settingsRequest)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Shop license has expired. Protected write operations are disabled. Please renew your subscription."));

        // Protected write operation (PATCH /catalog/brands/1/toggle-status) MUST BE BLOCKED (403)
        mockMvc.perform(patch("/api/v1/catalog/brands/1/toggle-status")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Shop license has expired. Protected write operations are disabled. Please renew your subscription."));

        // Protected write operation (DELETE /catalog/products/1) MUST BE BLOCKED (403)
        mockMvc.perform(delete("/api/v1/catalog/products/1")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Shop license has expired. Protected write operations are disabled. Please renew your subscription."));

        // Verify audit log has LICENSE_EXPIRED
        List<LicenseAuditLog> logs = licenseAuditLogRepository.findByTenantIdOrderByCreatedAtDesc("shop-trial-a");
        assertThat(logs).extracting(LicenseAuditLog::getAction).contains(LicenseAction.LICENSE_EXPIRED);
    }

    // =========================================================================
    // 5. EXPIRED TENANT CAN STILL READ HISTORICAL DATA & REPORTS
    // =========================================================================

    @Test
    @DisplayName("5. Expired Tenant can view historical catalog, sales, inventory, and profile via GET")
    void testExpiredTenantCanReadHistoricalData() throws Exception {
        TenantLicense license = licenseService.initializeTrial(testTenantA, baseTime);
        Instant expiredTime = license.getGracePeriodEndsAt().plusSeconds(100);
        testClock.setFixed(expiredTime);

        // GET /catalog/brands -> 200 OK
        mockMvc.perform(get("/api/v1/catalog/brands")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk());

        // GET /catalog/products -> 200 OK
        mockMvc.perform(get("/api/v1/catalog/products")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk());

        // GET /inventory -> 200 OK
        mockMvc.perform(get("/api/v1/inventory")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk());

        // GET /tenant/profile -> 200 OK
        mockMvc.perform(get("/api/v1/tenant/profile")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk());

        // GET /tenant/settings -> 200 OK
        mockMvc.perform(get("/api/v1/tenant/settings")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk());
    }

    // =========================================================================
    // 6. EXPIRED TENANT CAN STILL LOGIN AND LOGOUT
    // =========================================================================

    @Test
    @DisplayName("6. Expired tenant users can still authenticate and logout")
    void testExpiredTenantCanLoginAndLogout() throws Exception {
        TenantLicense license = licenseService.initializeTrial(testTenantA, baseTime);
        Instant expiredTime = license.getGracePeriodEndsAt().plusSeconds(200);
        testClock.setFixed(expiredTime);

        // Login via POST /api/v1/auth/login
        LoginRequest loginRequest = LoginRequest.builder()
                .usernameOrEmail("owner_a")
                .password("Password123!")
                .tenantId("shop-trial-a")
                .build();
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andReturn();

        String responseJson = loginResult.getResponse().getContentAsString();
        String refreshToken = objectMapper.readTree(responseJson).path("data").path("refreshToken").asText();

        // Logout via POST /api/v1/auth/logout with actual refresh token
        LogoutRequest logoutRequest = new LogoutRequest(refreshToken);
        mockMvc.perform(post("/api/v1/auth/logout")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(logoutRequest)))
                .andExpect(status().isOk());
    }

    // =========================================================================
    // 7. AUDIT LOG IDEMPOTENCY
    // =========================================================================

    @Test
    @DisplayName("7. Audit logs are idempotent: repeated evaluations do not create duplicates")
    void testAuditLogIdempotency() {
        licenseService.initializeTrial(testTenantA, baseTime);
        int initialCount = licenseAuditLogRepository.findByTenantIdOrderByCreatedAtDesc("shop-trial-a").size();
        assertThat(initialCount).isEqualTo(1); // TRIAL_STARTED

        // Evaluate multiple times at baseTime
        licenseService.evaluateAndSyncLicenseStatus("shop-trial-a");
        licenseService.evaluateAndSyncLicenseStatus("shop-trial-a");
        licenseService.getLicenseStatus("shop-trial-a");

        int countAfterRepeated = licenseAuditLogRepository.findByTenantIdOrderByCreatedAtDesc("shop-trial-a").size();
        assertThat(countAfterRepeated).isEqualTo(1);

        // Advance into grace period
        testClock.setFixed(baseTime.plus(8, ChronoUnit.DAYS));
        licenseService.evaluateAndSyncLicenseStatus("shop-trial-a");
        int countInGrace = licenseAuditLogRepository.findByTenantIdOrderByCreatedAtDesc("shop-trial-a").size();
        assertThat(countInGrace).isEqualTo(3); // TRIAL_STARTED, TRIAL_EXPIRED, GRACE_PERIOD_STARTED

        // Repeated calls in grace period
        licenseService.evaluateAndSyncLicenseStatus("shop-trial-a");
        licenseService.getLicenseStatus("shop-trial-a");
        assertThat(licenseAuditLogRepository.findByTenantIdOrderByCreatedAtDesc("shop-trial-a")).hasSize(3);
    }

    // =========================================================================
    // 8. TENANT ISOLATION
    // =========================================================================

    @Test
    @DisplayName("8. Tenant Isolation: Tenant A's license expiry never impacts Tenant B's active trial")
    void testTenantIsolation() throws Exception {
        licenseService.initializeTrial(testTenantA, baseTime);

        // Advance time 8 days and initialize Tenant B
        Instant t8 = baseTime.plus(8, ChronoUnit.DAYS);
        testClock.setFixed(t8);
        licenseService.initializeTrial(testTenantB, t8);

        // Advance time to 12 days: Tenant A is EXPIRED (12 > 10), Tenant B is TRIAL_ACTIVE (4 days in, 4 < 7)
        Instant t12 = baseTime.plus(12, ChronoUnit.DAYS);
        testClock.setFixed(t12);

        // Tenant A: Write is BLOCKED (403)
        CreateBrandRequest brandA = CreateBrandRequest.builder().name("Brand A " + System.currentTimeMillis()).code("BA-" + System.currentTimeMillis()).build();
        mockMvc.perform(post("/api/v1/catalog/brands")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(brandA)))
                .andExpect(status().isForbidden());

        // Tenant B: Write SUCCEEDS (201)
        CreateBrandRequest brandB = CreateBrandRequest.builder().name("Brand B " + System.currentTimeMillis()).code("BB-" + System.currentTimeMillis()).build();
        mockMvc.perform(post("/api/v1/catalog/brands")
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(brandB)))
                .andExpect(status().isCreated());
    }

    // =========================================================================
    // 9. SUPER ADMIN IS EXEMPT FROM LICENSE RESTRICTIONS
    // =========================================================================

    @Test
    @DisplayName("9. Super Admin is exempt from license restrictions on write operations")
    void testSuperAdminExemptFromLicenseBlock() throws Exception {
        TenantLicense license = licenseService.initializeTrial(testTenantA, baseTime);
        Instant expiredTime = license.getGracePeriodEndsAt().plusSeconds(500);
        testClock.setFixed(expiredTime);

        // Super Admin operating with X-Tenant-ID header for expired tenant
        CreateBrandRequest brandRequest = CreateBrandRequest.builder()
                .name("Super Admin Brand " + System.currentTimeMillis())
                .code("SAB-" + System.currentTimeMillis())
                .build();

        mockMvc.perform(post("/api/v1/catalog/brands")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .header("X-Tenant-ID", "shop-trial-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(brandRequest)))
                .andExpect(status().isCreated());
    }

    // =========================================================================
    // 10. SUSPENDED & REVOKED LICENSES BLOCK WRITE OPERATIONS
    // =========================================================================

    @Test
    @DisplayName("10. Manually SUSPENDED or REVOKED license blocks write operations")
    void testSuspendedAndRevokedLicenseBlocksWrites() throws Exception {
        TenantLicense license = licenseService.initializeTrial(testTenantA, baseTime);
        license.setLicenseStatus(LicenseStatus.SUSPENDED);
        tenantLicenseRepository.save(license);

        CreateBrandRequest brandRequest = CreateBrandRequest.builder()
                .name("Suspended Brand")
                .code("SB-" + System.currentTimeMillis())
                .build();

        mockMvc.perform(post("/api/v1/catalog/brands")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(brandRequest)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Shop license is suspended or revoked. Protected operations are disabled."));

        // Switch to REVOKED
        license = tenantLicenseRepository.findByTenantId("shop-trial-a").orElseThrow();
        license.setLicenseStatus(LicenseStatus.REVOKED);
        tenantLicenseRepository.save(license);

        mockMvc.perform(post("/api/v1/catalog/brands")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(brandRequest)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Shop license is suspended or revoked. Protected operations are disabled."));
    }

    // =========================================================================
    // 11. REMAINING DAYS CALCULATION ACCURACY
    // =========================================================================

    @Test
    @DisplayName("11. Remaining days accurately calculated across trial, grace, and expired states")
    void testRemainingDaysCalculation() {
        licenseService.initializeTrial(testTenantA, baseTime);

        // Day 0: 7 days remaining
        LicenseStatusDto d0 = licenseService.getLicenseStatus("shop-trial-a");
        assertThat(d0.getRemainingDays()).isEqualTo(7);

        // Day 3: 4 days remaining
        testClock.setFixed(baseTime.plus(3, ChronoUnit.DAYS));
        LicenseStatusDto d3 = licenseService.getLicenseStatus("shop-trial-a");
        assertThat(d3.getRemainingDays()).isEqualTo(4);

        // Day 6.5: 1 day remaining
        testClock.setFixed(baseTime.plus(6, ChronoUnit.DAYS).plus(12, ChronoUnit.HOURS));
        LicenseStatusDto d6 = licenseService.getLicenseStatus("shop-trial-a");
        assertThat(d6.getRemainingDays()).isEqualTo(1);

        // Day 7.5: In grace period, 3 days remaining of grace
        testClock.setFixed(baseTime.plus(7, ChronoUnit.DAYS).plus(12, ChronoUnit.HOURS));
        LicenseStatusDto d7 = licenseService.getLicenseStatus("shop-trial-a");
        assertThat(d7.getLicenseStatus()).isEqualTo("GRACE_PERIOD");
        assertThat(d7.getRemainingDays()).isEqualTo(3);

        // Day 9.5: In grace period, 1 day remaining of grace
        testClock.setFixed(baseTime.plus(9, ChronoUnit.DAYS).plus(12, ChronoUnit.HOURS));
        LicenseStatusDto d9 = licenseService.getLicenseStatus("shop-trial-a");
        assertThat(d9.getRemainingDays()).isEqualTo(1);

        // Day 11: Expired, 0 remaining days
        testClock.setFixed(baseTime.plus(11, ChronoUnit.DAYS));
        LicenseStatusDto d11 = licenseService.getLicenseStatus("shop-trial-a");
        assertThat(d11.getLicenseStatus()).isEqualTo("EXPIRED");
        assertThat(d11.getRemainingDays()).isEqualTo(0);
    }
}
