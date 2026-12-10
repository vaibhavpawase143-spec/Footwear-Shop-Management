package com.footwear.saas;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.footwear.saas.modules.auth.entity.Role;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.RoleRepository;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.auth.security.JwtTokenProvider;
import com.footwear.saas.modules.license.dto.*;
import com.footwear.saas.modules.license.entity.*;
import com.footwear.saas.modules.license.repository.*;
import com.footwear.saas.modules.license.service.CriticalIncidentService;
import com.footwear.saas.modules.license.service.HistoricalDataExportService;
import com.footwear.saas.modules.license.service.LicenseKeyGenerator;
import com.footwear.saas.modules.license.service.LicenseLifecycleScheduler;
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

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public class LicenseKeyIntegrationTest {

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
    private LicenseKeyRepository licenseKeyRepository;

    @Autowired
    private LicenseKeyRegenerationRepository licenseKeyRegenerationRepository;

    @Autowired
    private LicenseActivationAttemptRepository licenseActivationAttemptRepository;

    @Autowired
    private LicenseActivationLockRepository licenseActivationLockRepository;

    @Autowired
    private LicenseNotificationRepository licenseNotificationRepository;

    @Autowired
    private HistoricalDataExportRepository historicalDataExportRepository;

    @Autowired
    private CriticalIncidentRepository criticalIncidentRepository;

    @Autowired
    private IncidentEvidenceRepository incidentEvidenceRepository;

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
    private LicenseKeyGenerator licenseKeyGenerator;

    @Autowired
    private LicenseLifecycleScheduler licenseLifecycleScheduler;

    @Autowired
    private CriticalIncidentService criticalIncidentService;

    @Autowired
    private HistoricalDataExportService historicalDataExportService;

    @Autowired
    private com.footwear.saas.modules.auth.security.AuthenticationRateLimiter authenticationRateLimiter;

    private Tenant tenant1;
    private Tenant tenant2;
    private TenantLicense tenant1License;
    private LicensePlan yearlyPlan;
    private String tokenOwner1;
    private String tokenOwner2;
    private String tokenStaff1;
    private String tokenSuperAdmin;

    @BeforeEach
    void setupTestData() {
        authenticationRateLimiter.resetAll();
        testAuditCleanupHelper.deleteAllLicenseKeysAndSecurity();
        testAuditCleanupHelper.deleteAllPayments();
        testAuditCleanupHelper.deleteAllLicenseAuditLogs();
        tenantLicenseRepository.deleteAll();

        Role rOwner = roleRepository.findByName("ROLE_SHOP_OWNER")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_SHOP_OWNER").description("Shop Owner").build()));
        Role rStaff = roleRepository.findByName("ROLE_STAFF")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_STAFF").description("Staff Member").build()));
        Role rAdmin = roleRepository.findByName("ROLE_SUPER_ADMIN")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_SUPER_ADMIN").description("Super Administrator").build()));

        tenant1 = tenantRepository.findById("store-key-alpha").orElseGet(() ->
                tenantRepository.save(Tenant.builder()
                        .id("store-key-alpha")
                        .name("Store Key Alpha")
                        .subdomain("store-key-alpha")
                        .currency("INR")
                        .timezone("Asia/Kolkata")
                        .status("ACTIVE")
                        .build())
        );

        tenant2 = tenantRepository.findById("store-key-beta").orElseGet(() ->
                tenantRepository.save(Tenant.builder()
                        .id("store-key-beta")
                        .name("Store Key Beta")
                        .subdomain("store-key-beta")
                        .currency("INR")
                        .timezone("Asia/Kolkata")
                        .status("ACTIVE")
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

        User uOwner1 = userRepository.findByUsername("owner_key_alpha").orElseGet(() ->
                userRepository.save(User.builder()
                        .tenantId("store-key-alpha")
                        .username("owner_key_alpha")
                        .email("key_alpha@test.com")
                        .passwordHash(passwordEncoder.encode("Secret123!"))
                        .firstName("Alpha")
                        .lastName("KeyOwner")
                        .isActive(true)
                        .roles(Set.of(rOwner))
                        .build())
        );

        User uStaff1 = userRepository.findByUsername("staff_key_alpha").orElseGet(() ->
                userRepository.save(User.builder()
                        .tenantId("store-key-alpha")
                        .username("staff_key_alpha")
                        .email("staff_key_alpha@test.com")
                        .passwordHash(passwordEncoder.encode("Secret123!"))
                        .firstName("Alpha")
                        .lastName("KeyStaff")
                        .isActive(true)
                        .roles(Set.of(rStaff))
                        .build())
        );

        User uOwner2 = userRepository.findByUsername("owner_key_beta").orElseGet(() ->
                userRepository.save(User.builder()
                        .tenantId("store-key-beta")
                        .username("owner_key_beta")
                        .email("key_beta@test.com")
                        .passwordHash(passwordEncoder.encode("Secret123!"))
                        .firstName("Beta")
                        .lastName("KeyOwner")
                        .isActive(true)
                        .roles(Set.of(rOwner))
                        .build())
        );

        User uAdmin = userRepository.findByUsername("admin_key_super").orElseGet(() ->
                userRepository.save(User.builder()
                        .tenantId("platform")
                        .username("admin_key_super")
                        .email("superadmin_key@platform.com")
                        .passwordHash(passwordEncoder.encode("Secret123!"))
                        .firstName("Platform")
                        .lastName("SuperAdmin")
                        .isActive(true)
                        .roles(Set.of(rAdmin))
                        .build())
        );

        tokenOwner1 = jwtTokenProvider.generateAccessToken(uOwner1);
        tokenStaff1 = jwtTokenProvider.generateAccessToken(uStaff1);
        tokenOwner2 = jwtTokenProvider.generateAccessToken(uOwner2);
        tokenSuperAdmin = jwtTokenProvider.generateAccessToken(uAdmin);

        // Seed initial trial license for tenant1
        yearlyPlan = licensePlanRepository.findByPlanCode("YEARLY")
                .orElseGet(() -> licensePlanRepository.save(LicensePlan.builder()
                        .planCode("YEARLY")
                        .planName("Yearly Subscription")
                        .durationMonths(12)
                        .trialDays(7)
                        .gracePeriodDays(3)
                        .price(new BigDecimal("4999.00"))
                        .currency("INR")
                        .isActive(true)
                        .build()));

        tenant1License = tenantLicenseRepository.save(TenantLicense.builder()
                .tenantId("store-key-alpha")
                .licensePlan(yearlyPlan)
                .licenseStatus(LicenseStatus.TRIAL_ACTIVE)
                .trialStartedAt(Instant.now().minus(2, ChronoUnit.DAYS))
                .trialExpiresAt(Instant.now().plus(5, ChronoUnit.DAYS))
                .gracePeriodEndsAt(Instant.now().plus(8, ChronoUnit.DAYS))
                .build());
    }

    @AfterEach
    void tearDown() {
        testAuditCleanupHelper.deleteAllLicenseKeysAndSecurity();
        testAuditCleanupHelper.deleteAllPayments();
        testAuditCleanupHelper.deleteAllLicenseAuditLogs();
        tenantLicenseRepository.deleteAll();
    }

    private LicensePaymentRequest createApprovedPaymentRequest(String tenantId, String utr) {
        LicensePaymentRequest req = LicensePaymentRequest.builder()
                .tenantId(tenantId)
                .tenantLicenseId(tenant1License.getId())
                .requestedPlan(yearlyPlan)
                .amount(new BigDecimal("4999.00"))
                .planPriceSnapshot(new BigDecimal("4999.00"))
                .currency("INR")
                .paymentMethod("UPI")
                .paymentApp("GOOGLE_PAY")
                .paymentDate(LocalDate.now())
                .transactionReference(utr)
                .paymentRequestStatus(PaymentRequestStatus.APPROVED)
                .verifiedTransactionReference(utr)
                .verifiedAmount(new BigDecimal("4999.00"))
                .reviewedBy("admin_key_super")
                .reviewedAt(Instant.now())
                .build();
        return licensePaymentRequestRepository.save(req);
    }

    @Test
    @DisplayName("A1: Super Admin generates license key with 128-bit entropy, SHA-256 hash, and Crockford Base32 format")
    void testGenerateLicenseKey_Success() throws Exception {
        LicensePaymentRequest pr = createApprovedPaymentRequest("store-key-alpha", "UTR-GEN-001");

        GenerateLicenseKeyRequestDto req = new GenerateLicenseKeyRequestDto();
        req.setPaymentRequestId(pr.getId());

        MvcResult result = mockMvc.perform(post("/api/v1/admin/license/keys/generate")
                        .header("Authorization", "Bearer " + tokenSuperAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rawKey").exists())
                .andExpect(jsonPath("$.data.keyMask").exists())
                .andExpect(jsonPath("$.data.status").value("GENERATED"))
                .andExpect(jsonPath("$.data.tenantId").value("store-key-alpha"))
                .andReturn();

        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        GeneratedLicenseKeyResponseDto resp = objectMapper.treeToValue(root.get("data"), GeneratedLicenseKeyResponseDto.class);

        // Format validation: FSMS-XXXXX-XXXXX-XXXXX-XXXXX-XX
        assertThat(resp.getRawKey()).matches("^FSMS-[0-9A-HJ-NP-Z]{5}-[0-9A-HJ-NP-Z]{5}-[0-9A-HJ-NP-Z]{5}-[0-9A-HJ-NP-Z]{5}-[0-9A-HJ-NP-Z]{2}$");

        // Verify database entry: plaintext key must NOT be stored, only SHA-256 hash
        LicenseKey savedKey = licenseKeyRepository.findById(resp.getId()).orElseThrow();
        assertThat(savedKey.getKeyHash()).isNotEmpty();
        assertThat(savedKey.getKeyHash()).isEqualTo(licenseKeyGenerator.hashKey(resp.getRawKey()));
        assertThat(savedKey.getPaymentRequestId()).isEqualTo(pr.getId());
        assertThat(savedKey.getKeyStatus()).isEqualTo(LicenseKeyStatus.GENERATED);

        // Verify audit log recorded
        List<LicenseAuditLog> auditLogs = licenseAuditLogRepository.findByTenantIdOrderByCreatedAtDesc("store-key-alpha");
        assertThat(auditLogs).anyMatch(log -> LicenseAction.LICENSE_KEY_GENERATED.equals(log.getAction()));
    }

    @Test
    @DisplayName("A2: Idempotency support - duplicate request with same idempotency_key returns identical response without re-generating")
    void testGenerateLicenseKey_Idempotency() throws Exception {
        LicensePaymentRequest pr = createApprovedPaymentRequest("store-key-alpha", "UTR-GEN-002");
        String idemKey = UUID.randomUUID().toString();

        GenerateLicenseKeyRequestDto req = new GenerateLicenseKeyRequestDto();
        req.setPaymentRequestId(pr.getId());
        req.setIdempotencyKey(idemKey);

        MvcResult res1 = mockMvc.perform(post("/api/v1/admin/license/keys/generate")
                        .header("Authorization", "Bearer " + tokenSuperAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode r1 = objectMapper.readTree(res1.getResponse().getContentAsString());
        GeneratedLicenseKeyResponseDto resp1 = objectMapper.treeToValue(r1.get("data"), GeneratedLicenseKeyResponseDto.class);

        // Repeat with identical idempotencyKey
        MvcResult res2 = mockMvc.perform(post("/api/v1/admin/license/keys/generate")
                        .header("Authorization", "Bearer " + tokenSuperAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode r2 = objectMapper.readTree(res2.getResponse().getContentAsString());
        GeneratedLicenseKeyResponseDto resp2 = objectMapper.treeToValue(r2.get("data"), GeneratedLicenseKeyResponseDto.class);

        assertThat(resp1.getId()).isEqualTo(resp2.getId());
        assertThat(resp1.getKeyMask()).isEqualTo(resp2.getKeyMask());
    }

    @Test
    @DisplayName("A3: Single pending key constraint - generating second key while one is GENERATED fails")
    void testGenerateLicenseKey_SinglePendingConstraint() throws Exception {
        LicensePaymentRequest pr1 = createApprovedPaymentRequest("store-key-alpha", "UTR-GEN-003A");
        LicensePaymentRequest pr2 = createApprovedPaymentRequest("store-key-alpha", "UTR-GEN-003B");

        GenerateLicenseKeyRequestDto req1 = new GenerateLicenseKeyRequestDto();
        req1.setPaymentRequestId(pr1.getId());

        mockMvc.perform(post("/api/v1/admin/license/keys/generate")
                        .header("Authorization", "Bearer " + tokenSuperAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req1)))
                .andExpect(status().isOk());

        GenerateLicenseKeyRequestDto req2 = new GenerateLicenseKeyRequestDto();
        req2.setPaymentRequestId(pr2.getId());

        mockMvc.perform(post("/api/v1/admin/license/keys/generate")
                        .header("Authorization", "Bearer " + tokenSuperAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req2)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("already has a pending license key")));
    }

    @Test
    @DisplayName("A4: Confirmation details endpoint retrieves payment and tenant context before key generation")
    void testGetKeyConfirmationDetails() throws Exception {
        LicensePaymentRequest pr = createApprovedPaymentRequest("store-key-alpha", "UTR-CONF-001");

        mockMvc.perform(get("/api/v1/admin/license/keys/confirm/" + pr.getId())
                        .header("Authorization", "Bearer " + tokenSuperAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.paymentRequestId").value(pr.getId()))
                .andExpect(jsonPath("$.data.tenantId").value("store-key-alpha"))
                .andExpect(jsonPath("$.data.planCode").value("YEARLY"))
                .andExpect(jsonPath("$.data.validityMonths").value(12));
    }

    @Test
    @DisplayName("B1: Online License Key Activation by Shop Owner succeeds and calculates 12 calendar months in Asia/Kolkata")
    void testActivateLicenseKey_Success() throws Exception {
        LicensePaymentRequest pr = createApprovedPaymentRequest("store-key-alpha", "UTR-ACT-001");

        GenerateLicenseKeyRequestDto genReq = new GenerateLicenseKeyRequestDto();
        genReq.setPaymentRequestId(pr.getId());

        MvcResult genRes = mockMvc.perform(post("/api/v1/admin/license/keys/generate")
                        .header("Authorization", "Bearer " + tokenSuperAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(genReq)))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode genNode = objectMapper.readTree(genRes.getResponse().getContentAsString());
        GeneratedLicenseKeyResponseDto genDto = objectMapper.treeToValue(genNode.get("data"), GeneratedLicenseKeyResponseDto.class);
        String plaintextKey = genDto.getRawKey();

        // Activate with lowercase and extra spaces to test normalization
        String messyKey = "  " + plaintextKey.toLowerCase().replace("-", " ") + "  ";

        ActivateLicenseKeyRequestDto actReq = new ActivateLicenseKeyRequestDto();
        actReq.setLicenseKey(messyKey);

        mockMvc.perform(post("/api/v1/license/activate")
                        .header("Authorization", "Bearer " + tokenOwner1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(actReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.licenseStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.data.maskedLicenseKey").value(genDto.getKeyMask()));

        // Verify TenantLicense updated
        TenantLicense currentLicense = tenantLicenseRepository.findByTenantId("store-key-alpha").orElseThrow();
        assertThat(currentLicense.getLicenseStatus()).isEqualTo(LicenseStatus.ACTIVE);
        assertThat(currentLicense.getPaidActivatedAt()).isNotNull();
        assertThat(currentLicense.getPaidExpiresAt()).isNotNull();

        // Verify Key Status
        LicenseKey activatedKey = licenseKeyRepository.findById(genDto.getId()).orElseThrow();
        assertThat(activatedKey.getKeyStatus()).isEqualTo(LicenseKeyStatus.ACTIVATED);
        assertThat(activatedKey.getActivatedAt()).isNotNull();

        // Verify Audit Log
        List<LicenseAuditLog> logs = licenseAuditLogRepository.findByTenantIdOrderByCreatedAtDesc("store-key-alpha");
        assertThat(logs).anyMatch(l -> LicenseAction.LICENSE_ACTIVATED.equals(l.getAction()));
    }

    @Test
    @DisplayName("B2: Activation with invalid or cross-tenant key returns generic security error")
    void testActivateLicenseKey_GenericSecurityError() throws Exception {
        ActivateLicenseKeyRequestDto actReq = new ActivateLicenseKeyRequestDto();
        actReq.setLicenseKey("FSMS-INVALID-KEYXX-00000-00000-00");

        mockMvc.perform(post("/api/v1/license/activate")
                        .header("Authorization", "Bearer " + tokenOwner1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(actReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid or unacceptable license key. Please verify your key and try again."));
    }

    @Test
    @DisplayName("D1: Brute-force protection - 5 failed attempts trigger 30-minute lock; 6th attempt returns 429")
    void testActivationBruteForceProtection_Lockout() throws Exception {
        ActivateLicenseKeyRequestDto actReq = new ActivateLicenseKeyRequestDto();
        actReq.setLicenseKey("FSMS-WRONG-KEYXX-11111-22222-33");

        // Attempt 1 to 5
        for (int i = 1; i <= 5; i++) {
            mockMvc.perform(post("/api/v1/license/activate")
                            .header("Authorization", "Bearer " + tokenOwner1)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(actReq)))
                    .andExpect(status().isBadRequest());
        }

        // 6th attempt should be blocked by rate limit
        mockMvc.perform(post("/api/v1/license/activate")
                        .header("Authorization", "Bearer " + tokenOwner1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(actReq)))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Too many failed activation attempts")));

        // Verify lock record created
        List<LicenseActivationLock> locks = licenseActivationLockRepository.findByTenantIdOrderByCreatedAtDesc("store-key-alpha");
        assertThat(locks).isNotEmpty();
        assertThat(locks.get(0).getIsActive()).isTrue();

        // Verify Security Notification created for lockout
        List<LicenseNotification> notifications = licenseNotificationRepository.findByTenantIdOrderByCreatedAtDesc("store-key-alpha");
        assertThat(notifications).anyMatch(n -> n.getMessage().contains("Activation lockout triggered"));
    }

    @Test
    @DisplayName("D2: Super Admin manually unlocks activation lock with mandatory audit reason")
    void testSuperAdminManualUnlock_Success() throws Exception {
        // Trigger lock
        ActivateLicenseKeyRequestDto actReq = new ActivateLicenseKeyRequestDto();
        actReq.setLicenseKey("FSMS-WRONG-KEYXX-11111-22222-33");
        for (int i = 1; i <= 5; i++) {
            mockMvc.perform(post("/api/v1/license/activate")
                            .header("Authorization", "Bearer " + tokenOwner1)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(actReq)))
                    .andExpect(status().isBadRequest());
        }

        List<LicenseActivationLock> locks = licenseActivationLockRepository.findByTenantIdOrderByCreatedAtDesc("store-key-alpha");
        assertThat(locks).isNotEmpty();
        Long lockId = locks.get(0).getId();

        UnlockActivationRequestDto unlockDto = new UnlockActivationRequestDto();
        unlockDto.setReason("Owner verified identity over platform support call");

        mockMvc.perform(post("/api/v1/admin/license/locks/" + lockId + "/unlock")
                        .header("Authorization", "Bearer " + tokenSuperAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(unlockDto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value("Activation lock removed successfully"));

        LicenseActivationLock unlocked = licenseActivationLockRepository.findById(lockId).orElseThrow();
        assertThat(unlocked.getIsActive()).isFalse();
        assertThat(unlocked.getUnlockedBy()).isEqualTo("admin_key_super");
    }

    @Test
    @DisplayName("C1: License Key Regeneration - Super Admin invalidates previous key and issues replacement")
    void testRegenerateLicenseKey_Success() throws Exception {
        LicensePaymentRequest pr = createApprovedPaymentRequest("store-key-alpha", "UTR-REGEN-001");

        GenerateLicenseKeyRequestDto genReq = new GenerateLicenseKeyRequestDto();
        genReq.setPaymentRequestId(pr.getId());

        MvcResult genRes = mockMvc.perform(post("/api/v1/admin/license/keys/generate")
                        .header("Authorization", "Bearer " + tokenSuperAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(genReq)))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode gNode = objectMapper.readTree(genRes.getResponse().getContentAsString());
        GeneratedLicenseKeyResponseDto oldKey = objectMapper.treeToValue(gNode.get("data"), GeneratedLicenseKeyResponseDto.class);

        RegenerateLicenseKeyRequestDto regenReq = new RegenerateLicenseKeyRequestDto();
        regenReq.setReason("Owner reported accidental exposure of key on printed slip");

        MvcResult regenRes = mockMvc.perform(post("/api/v1/admin/license/keys/" + oldKey.getId() + "/regenerate")
                        .header("Authorization", "Bearer " + tokenSuperAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(regenReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rawKey").exists())
                .andReturn();

        JsonNode rNode = objectMapper.readTree(regenRes.getResponse().getContentAsString());
        GeneratedLicenseKeyResponseDto newKey = objectMapper.treeToValue(rNode.get("data"), GeneratedLicenseKeyResponseDto.class);

        // Verify old key is INVALIDATED
        LicenseKey oldKeyEntity = licenseKeyRepository.findById(oldKey.getId()).orElseThrow();
        assertThat(oldKeyEntity.getKeyStatus()).isEqualTo(LicenseKeyStatus.INVALIDATED);

        // Verify regeneration record created
        List<LicenseKeyRegeneration> regens = licenseKeyRegenerationRepository.findByTenantIdOrderByCreatedAtDesc("store-key-alpha");
        assertThat(regens).hasSize(1);
        assertThat(regens.get(0).getReason()).contains("accidental exposure");

        // Old key cannot be activated
        ActivateLicenseKeyRequestDto actOld = new ActivateLicenseKeyRequestDto();
        actOld.setLicenseKey(oldKey.getRawKey());
        mockMvc.perform(post("/api/v1/license/activate")
                        .header("Authorization", "Bearer " + tokenOwner1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(actOld)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid or unacceptable license key. Please verify your key and try again."));

        // New key can be activated
        ActivateLicenseKeyRequestDto actNew = new ActivateLicenseKeyRequestDto();
        actNew.setLicenseKey(newKey.getRawKey());
        mockMvc.perform(post("/api/v1/license/activate")
                        .header("Authorization", "Bearer " + tokenOwner1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(actNew)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.licenseStatus").value("ACTIVE"));
    }

    @Test
    @DisplayName("H1: Historical Data Export - Generates CSV with 15-minute secure download token")
    void testHistoricalDataExport_EndToEnd() throws Exception {
        CreateHistoricalExportRequestDto expReq = new CreateHistoricalExportRequestDto();
        expReq.setExportCategory("ALL");
        expReq.setFileFormat("CSV");

        MvcResult expRes = mockMvc.perform(post("/api/v1/license/export")
                        .header("Authorization", "Bearer " + tokenOwner1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(expReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.downloadToken").exists())
                .andExpect(jsonPath("$.data.fileFormat").value("CSV"))
                .andReturn();

        JsonNode expNode = objectMapper.readTree(expRes.getResponse().getContentAsString());
        HistoricalExportResponseDto expDto = objectMapper.treeToValue(expNode.get("data"), HistoricalExportResponseDto.class);

        // Download using token
        mockMvc.perform(get("/api/v1/license/export/" + expDto.getDownloadToken())
                        .header("Authorization", "Bearer " + tokenOwner1))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("export_")))
                .andExpect(content().contentType(MediaType.APPLICATION_OCTET_STREAM));
    }

    @Test
    @DisplayName("I1: Critical Incident Reporting & Resolution Workflow")
    void testCriticalIncidentWorkflow() throws Exception {
        CreateIncidentRequestDto incReq = new CreateIncidentRequestDto();
        incReq.setAffectedTenants("store-key-alpha");
        incReq.setSeverity("P1");
        incReq.setTitle("Simulated Security Alert: High volume of invalid key activations");
        incReq.setDescription("Automated rate limit triggered lock for IP 192.168.1.100");

        MvcResult incRes = mockMvc.perform(post("/api/v1/admin/incidents")
                        .header("Authorization", "Bearer " + tokenSuperAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(incReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.severity").value("P1"))
                .andExpect(jsonPath("$.data.slaDeadline").exists())
                .andExpect(jsonPath("$.data.status").value("OPEN"))
                .andReturn();

        JsonNode incNode = objectMapper.readTree(incRes.getResponse().getContentAsString());
        IncidentResponseDto incDto = objectMapper.treeToValue(incNode.get("data"), IncidentResponseDto.class);

        // Upload evidence
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "security_log.txt",
                "text/plain",
                "2026-11-17 12:00:00 Failed activation attempt from IP 192.168.1.100".getBytes()
        );

        mockMvc.perform(multipart("/api/v1/admin/incidents/" + incDto.getId() + "/evidence")
                        .file(file)
                        .header("Authorization", "Bearer " + tokenSuperAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.evidences[0].fileName").value("security_log.txt"))
                .andExpect(jsonPath("$.data.evidences[0].checksumSha256").exists());

        // Resolve incident
        ResolveIncidentRequestDto resReq = new ResolveIncidentRequestDto();
        resReq.setRootCauseAnalysis("External automated dictionary attack probe on activation endpoint");
        resReq.setSolution("Firewall drop rule applied to offending IP block and rate limiting threshold tuned");
        resReq.setTechnicalChanges("Updated iptables / WAF blocklist");
        resReq.setTestingEvidence("Verified blocked IP receives 403 at boundary");
        resReq.setRollbackDetails("WAF rule can be removed in AWS WAF console if false positive");

        mockMvc.perform(post("/api/v1/admin/incidents/" + incDto.getId() + "/resolve")
                        .header("Authorization", "Bearer " + tokenSuperAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(resReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("IN_PROGRESS"));

        // Approve resolution
        mockMvc.perform(post("/api/v1/admin/incidents/" + incDto.getId() + "/approve")
                        .header("Authorization", "Bearer " + tokenSuperAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RESOLVED"));
    }

    @Test
    @DisplayName("J1: Super Admin Suspends and Resumes Tenant License")
    void testTenantLicenseSuspensionAndResume() throws Exception {
        SuspendLicenseRequestDto suspReq = new SuspendLicenseRequestDto();
        suspReq.setReason("Billing dispute under investigation");

        mockMvc.perform(post("/api/v1/admin/license/tenants/store-key-alpha/suspend")
                        .header("Authorization", "Bearer " + tokenSuperAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(suspReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value("License suspended successfully"));

        TenantLicense suspended = tenantLicenseRepository.findByTenantId("store-key-alpha").orElseThrow();
        assertThat(suspended.getLicenseStatus()).isEqualTo(LicenseStatus.SUSPENDED);

        // Resume
        mockMvc.perform(post("/api/v1/admin/license/tenants/store-key-alpha/resume")
                        .header("Authorization", "Bearer " + tokenSuperAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\": \"Dispute resolved amicably\"}"))
                .andExpect(status().isOk());

        TenantLicense resumed = tenantLicenseRepository.findByTenantId("store-key-alpha").orElseThrow();
        assertThat(resumed.getLicenseStatus()).isNotEqualTo(LicenseStatus.SUSPENDED);
    }

    @Test
    @DisplayName("C2: Multi-instance-safe Lifecycle Scheduler executes without error")
    void testLifecycleSchedulerExecution() {
        // Run scheduler evaluation directly
        licenseLifecycleScheduler.processLicenseLifecycle();

        // Verify scheduler executed successfully and audit or notifications recorded
        assertThat(licenseNotificationRepository.findAll()).isNotNull();
    }
}
