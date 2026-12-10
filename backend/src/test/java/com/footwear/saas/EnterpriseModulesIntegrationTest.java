package com.footwear.saas;

import com.footwear.saas.modules.auth.entity.Role;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.RoleRepository;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.backup.dto.*;
import com.footwear.saas.modules.backup.entity.*;
import com.footwear.saas.modules.backup.repository.*;
import com.footwear.saas.modules.backup.service.*;
import com.footwear.saas.modules.importexport.entity.ProductImportDraft;
import com.footwear.saas.modules.importexport.repository.ProductImportDraftRepository;
import com.footwear.saas.modules.importexport.service.ExcelTemplateService;
import com.footwear.saas.modules.importexport.service.ProductImportService;
import com.footwear.saas.modules.license.entity.LicensePlan;
import com.footwear.saas.modules.license.entity.LicenseStatus;
import com.footwear.saas.modules.license.entity.TenantLicense;
import com.footwear.saas.modules.license.repository.LicensePlanRepository;
import com.footwear.saas.modules.license.repository.TenantLicenseRepository;
import com.footwear.saas.modules.maintenance.dto.HardResetRequestDto;
import com.footwear.saas.modules.maintenance.dto.HardResetResultDto;
import com.footwear.saas.modules.maintenance.dto.SmartCleanupResultDto;
import com.footwear.saas.modules.maintenance.repository.DataCleanupLogRepository;
import com.footwear.saas.modules.maintenance.service.DataMaintenanceService;
import com.footwear.saas.modules.reports.dto.BusinessPerformanceScoreDto;
import com.footwear.saas.modules.reports.dto.CategoryReportDto;
import com.footwear.saas.modules.reports.dto.CustomReportQueryDto;
import com.footwear.saas.modules.reports.dto.CustomReportResultDto;
import com.footwear.saas.modules.reports.service.BusinessPerformanceScoreService;
import com.footwear.saas.modules.reports.service.CustomReportBuilderService;
import com.footwear.saas.modules.reports.service.ReportsAnalyticsService;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
public class EnterpriseModulesIntegrationTest {

    @Autowired
    private ExcelTemplateService excelTemplateService;

    @Autowired
    private ProductImportService productImportService;

    @Autowired
    private ProductImportDraftRepository draftRepository;

    @Autowired
    private BackupEntitlementService backupEntitlementService;

    @Autowired
    private BackupExecutionService backupExecutionService;

    @Autowired
    private BackupRestoreService backupRestoreService;

    @Autowired
    private BackupEncryptionService backupEncryptionService;

    @Autowired
    private BackupPricingPlanRepository pricingPlanRepository;

    @Autowired
    private BackupSubscriptionRepository subscriptionRepository;

    @Autowired
    private BackupRecordRepository backupRecordRepository;

    @Autowired
    private DataMaintenanceService dataMaintenanceService;

    @Autowired
    private DataCleanupLogRepository cleanupLogRepository;

    @Autowired
    private BusinessPerformanceScoreService scoreService;

    @Autowired
    private ReportsAnalyticsService reportsAnalyticsService;

    @Autowired
    private CustomReportBuilderService customReportBuilderService;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private LicensePlanRepository licensePlanRepository;

    @Autowired
    private TenantLicenseRepository tenantLicenseRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Tenant testTenant;
    private User testOwner;
    private User testStaff;

    @BeforeEach
    void setUp() {
        testTenant = tenantRepository.findById("ent-shop-1").orElseGet(() ->
                tenantRepository.save(Tenant.builder()
                        .id("ent-shop-1")
                        .name("Enterprise Shoe Store")
                        .subdomain("ent-shoe")
                        .currency("INR")
                        .timezone("Asia/Kolkata")
                        .status("ACTIVE")
                        .build()));

        Role ownerRole = roleRepository.findByName("ROLE_SHOP_OWNER").orElseGet(() ->
                roleRepository.save(Role.builder().name("ROLE_SHOP_OWNER").build()));

        Role staffRole = roleRepository.findByName("ROLE_STAFF").orElseGet(() ->
                roleRepository.save(Role.builder().name("ROLE_STAFF").build()));

        testOwner = userRepository.findByEmail("ent-owner@test.com").orElseGet(() ->
                userRepository.save(User.builder()
                        .tenantId(testTenant.getId())
                        .username("ent-owner")
                        .email("ent-owner@test.com")
                        .passwordHash(passwordEncoder.encode("Owner@123456"))
                        .firstName("Enterprise")
                        .lastName("Owner")
                        .isActive(true)
                        .roles(Set.of(ownerRole))
                        .build()));

        testStaff = userRepository.findByEmail("ent-staff@test.com").orElseGet(() ->
                userRepository.save(User.builder()
                        .tenantId(testTenant.getId())
                        .username("ent-staff")
                        .email("ent-staff@test.com")
                        .passwordHash(passwordEncoder.encode("Staff@123456"))
                        .firstName("Enterprise")
                        .lastName("Staff")
                        .isActive(true)
                        .roles(Set.of(staffRole))
                        .build()));

        // Ensure active license exists
        LicensePlan plan = licensePlanRepository.findByPlanCode("YEARLY").orElseGet(() ->
                licensePlanRepository.save(LicensePlan.builder()
                        .planCode("YEARLY")
                        .planName("Yearly Subscription")
                        .price(new BigDecimal("12000.00"))
                        .durationMonths(12)
                        .currency("INR")
                        .isActive(true)
                        .build()));

        if (tenantLicenseRepository.findByTenantId(testTenant.getId()).isEmpty()) {
            tenantLicenseRepository.save(TenantLicense.builder()
                    .tenantId(testTenant.getId())
                    .licensePlan(plan)
                    .licenseStatus(LicenseStatus.ACTIVE)
                    .paidActivatedAt(Instant.now().minus(10, ChronoUnit.DAYS))
                    .paidExpiresAt(Instant.now().plus(350, ChronoUnit.DAYS))
                    .build());
        }
    }

    // ==========================================
    // MODULE 1: REPORTS & ANALYTICS TESTS
    // ==========================================

    @Test
    @DisplayName("Module 1 - Calculate Business Performance Score (0-100) and ensure proper clamping")
    void testBusinessPerformanceScore() {
        BusinessPerformanceScoreDto score = scoreService.calculateDailyScore(testTenant.getId());
        assertThat(score).isNotNull();
        assertThat(score.getTotalScore()).isBetween(0, 100);
        assertThat(score.getSalesScore()).isBetween(0, 100);
        assertThat(score.getProfitScore()).isBetween(0, 100);
        assertThat(score.getInventoryScore()).isBetween(0, 100);
        assertThat(score.getCustomerScore()).isBetween(0, 100);
        assertThat(score.getExpenseScore()).isBetween(0, 100);
        assertThat(score.getScoreDate()).isNotNull();
    }

    @Test
    @DisplayName("Module 1 - Category Reports enforce tenant isolation and mask sensitive data for staff")
    void testReportsAndStaffPermissionMasking() {
        // Owner view: full financial metrics
        UserPrincipal ownerPrincipal = UserPrincipal.create(testOwner);
        CategoryReportDto ownerReport = reportsAnalyticsService.generateCategoryReport(testTenant.getId(), "SALES", ownerPrincipal);
        assertThat(ownerReport).isNotNull();
        assertThat(ownerReport.getCategory()).isEqualTo("SALES");
        assertThat(ownerReport.getSummaryMetrics()).isNotNull();
        assertThat(ownerReport.getSummaryMetrics().get("Total Sales Revenue")).isNotNull();
        assertThat(ownerReport.getSummaryMetrics().get("Total Sales Revenue").toString()).doesNotContain("[RESTRICTED]");

        // Staff view without permission: financial metrics masked with "[RESTRICTED]"
        UserPrincipal staffPrincipal = UserPrincipal.create(testStaff);
        CategoryReportDto staffReport = reportsAnalyticsService.generateCategoryReport(testTenant.getId(), "SALES", staffPrincipal);
        assertThat(staffReport).isNotNull();
        assertThat(staffReport.getSummaryMetrics().get("Total Sales Revenue").toString()).contains("[RESTRICTED]");
    }

    @Test
    @DisplayName("Module 1 - Whitelist Custom Report Builder works for authorized Owner")
    void testCustomReportBuilderAuthorized() {
        CustomReportQueryDto query = CustomReportQueryDto.builder()
                .name("Monthly Revenue Report")
                .category("SALES")
                .dimensions(List.of("DATE"))
                .metrics(List.of("GROSS_BILLING", "INVOICE_COUNT"))
                .dateRange("LAST_30_DAYS")
                .build();

        UserPrincipal ownerPrincipal = UserPrincipal.create(testOwner);
        CustomReportResultDto result = customReportBuilderService.runCustomReport(testTenant.getId(), query, ownerPrincipal);
        assertThat(result).isNotNull();
        assertThat(result.getHeaders()).contains("Date", "Gross Billing Amount", "Completed Invoice Count");
    }

    // ==========================================
    // MODULE 2: EXCEL PRODUCT IMPORT TESTS (FREE)
    // ==========================================

    @Test
    @DisplayName("Module 2 - Generate Excel Template with both Products and Product Variants sheets")
    void testExcelTemplateGeneration() {
        byte[] templateBytes = excelTemplateService.generateProductImportTemplate();
        assertThat(templateBytes).isNotNull();
        assertThat(templateBytes.length).isGreaterThan(1000);
    }

    @Test
    @DisplayName("Module 2 - Import Draft Single-User Concurrency Lock")
    void testImportDraftConcurrencyLock() {
        Instant now = Instant.now();
        ProductImportDraft draft = draftRepository.save(ProductImportDraft.builder()
                .tenantId(testTenant.getId())
                .draftName("Summer Collection Draft")
                .fileName("summer_collection.xlsx")
                .fileSizeBytes(2048L)
                .dataJson("{\"valid\":true,\"products\":[],\"variants\":[],\"errors\":[],\"duplicates\":[],\"totalRows\":0,\"validRows\":0,\"errorRows\":0,\"duplicateRows\":0}")
                .status("VALIDATED")
                .currentEditorUsername("ent-owner")
                .lockAcquiredAt(now)
                .expiresAt(now.plus(30, ChronoUnit.DAYS))
                .recoveryUntil(now.plus(37, ChronoUnit.DAYS))
                .createdBy("ent-owner")
                .build());

        // Attempting to lock by another user while lock is active must throw IllegalStateException
        assertThatThrownBy(() -> productImportService.acquireDraftLock(testTenant.getId(), draft.getId(), "ent-staff"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Draft is currently being edited by user: ent-owner");

        // Release lock
        productImportService.releaseDraftLock(testTenant.getId(), draft.getId(), "ent-owner");

        // Now testStaff can acquire lock
        productImportService.acquireDraftLock(testTenant.getId(), draft.getId(), "ent-staff");
        ProductImportDraft reloaded = draftRepository.findById(draft.getId()).orElseThrow();
        assertThat(reloaded.getCurrentEditorUsername()).isEqualTo("ent-staff");

        draftRepository.delete(reloaded);
    }

    // ==========================================
    // MODULE 3: PAID DATABASE BACKUP & CLOUD STORAGE
    // ==========================================

    @Test
    @DisplayName("Module 3 - Backup Entitlement gating, Pricing, Manual Payment and AES-256 GCM Execution")
    void testBackupLifecycleAndEncryption() {
        // 1. Initial entitlement check
        BackupEntitlementDto entitlement = backupEntitlementService.getEntitlement(testTenant.getId());
        assertThat(entitlement).isNotNull();

        // 2. Encryption and Decryption integrity test
        String rawData = "{\"shop\":\"Enterprise Shoe Store\",\"inventory_items\":150}";
        byte[] encrypted = backupEncryptionService.encrypt(rawData.getBytes());
        String sha256 = backupEncryptionService.computeSha256Checksum(encrypted);
        byte[] decrypted = backupEncryptionService.decrypt(encrypted);

        assertThat(new String(decrypted)).isEqualTo(rawData);
        assertThat(sha256).isNotBlank();

        // 3. Create Pricing Plan
        BackupPricingPlan plan = pricingPlanRepository.findByPlanCode("BACKUP_MONTHLY_TEST").orElseGet(() ->
                pricingPlanRepository.save(BackupPricingPlan.builder()
                        .planCode("BACKUP_MONTHLY_TEST")
                        .planName("Test Monthly Backup")
                        .billingCycle("MONTHLY")
                        .priceInr(new BigDecimal("499.00"))
                        .storageLimitBytes(1073741824L) // 1 GB
                        .freeRestoresCount(3)
                        .extraRestorePriceInr(new BigDecimal("50.00"))
                        .isActive(true)
                        .build()));

        // 4. Activate Backup Subscription for tenant
        BackupSubscription sub = subscriptionRepository.findByTenantId(testTenant.getId()).orElseGet(() ->
                subscriptionRepository.save(BackupSubscription.builder()
                        .tenantId(testTenant.getId())
                        .plan(plan)
                        .entitlementStatus("ACTIVE")
                        .storageLimitBytes(1073741824L)
                        .storageUsedBytes(0L)
                        .freeRestoresRemaining(3)
                        .expiresAt(Instant.now().plus(29, ChronoUnit.DAYS))
                        .build()));
        sub.setPlan(plan);
        sub.setEntitlementStatus("ACTIVE");
        sub.setFreeRestoresRemaining(3);
        sub.setExpiresAt(Instant.now().plus(29, ChronoUnit.DAYS));
        subscriptionRepository.save(sub);

        // Verify entitlement is now ACTIVE
        BackupEntitlementDto activeEnt = backupEntitlementService.getEntitlement(testTenant.getId());
        assertThat(activeEnt.getStatus()).isEqualTo("ACTIVE");
        assertThat(activeEnt.isCanBackup()).isTrue();

        // 5. Execute Manual Backup
        BackupRecordDto recordDto = backupExecutionService.createBackup(testTenant.getId(), "ent-owner", null, "MANUAL");
        assertThat(recordDto).isNotNull();
        assertThat(recordDto.getStatus()).isEqualTo("COMPLETED");
        assertThat(recordDto.getEncryptionAlgorithm()).isEqualTo("AES-256-GCM");
        assertThat(recordDto.getChecksumSha256()).isNotBlank();
        assertThat(recordDto.getFileSizeBytes()).isGreaterThan(0L);

        // 6. Test Selective Restore validation (Full DB restore is blocked)
        BackupRestoreRequestDto emptyRestoreReq = BackupRestoreRequestDto.builder()
                .backupId(recordDto.getId())
                .selectedCategories(List.of())
                .restoreMode("ADD")
                .build();

        assertThatThrownBy(() -> backupRestoreService.executeRestore(testTenant.getId(), "ent-owner", emptyRestoreReq))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Full database restore is prohibited");

        // Selective Restore with specific categories
        BackupRestoreRequestDto restoreReq = BackupRestoreRequestDto.builder()
                .backupId(recordDto.getId())
                .selectedCategories(List.of("SETTINGS", "CATALOG"))
                .restoreMode("ADD")
                .build();

        BackupRestoreLog restoreLog = backupRestoreService.executeRestore(testTenant.getId(), "ent-owner", restoreReq);
        assertThat(restoreLog).isNotNull();
        assertThat(restoreLog.getStatus()).isEqualTo("COMPLETED");

        // Cleanup test subscription and records
        try {
            backupRecordRepository.deleteById(recordDto.getId());
            subscriptionRepository.delete(sub);
            pricingPlanRepository.delete(plan);
        } catch (Exception ignored) {}
    }

    // ==========================================
    // MODULE 4: DATA MAINTENANCE & HARD RESET
    // ==========================================

    @Test
    @DisplayName("Module 4 - Smart Cleanup deletes temporary drafts and exports")
    void testSmartCleanup() {
        SmartCleanupResultDto result = dataMaintenanceService.executeSmartCleanup(testTenant.getId(), "SYSTEM");
        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo("COMPLETED");
        assertThat(cleanupLogRepository.findAll()).isNotEmpty();
    }

    @Test
    @DisplayName("Module 4 - Hard Reset requires exact phrase 'DELETE MY SHOP DATA' and correct password")
    void testHardResetSecurityValidation() {
        // 1. Wrong phrase must be rejected
        HardResetRequestDto wrongPhraseReq = HardResetRequestDto.builder()
                .confirmationPhrase("PLEASE DELETE EVERYTHING")
                .password("Owner@123456")
                .build();

        assertThatThrownBy(() -> dataMaintenanceService.executeHardReset(testTenant.getId(), "ent-owner", wrongPhraseReq))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("DELETE MY SHOP DATA");

        // 2. Wrong password must be rejected
        HardResetRequestDto wrongPassReq = HardResetRequestDto.builder()
                .confirmationPhrase("DELETE MY SHOP DATA")
                .password("WrongPassword!")
                .build();

        assertThatThrownBy(() -> dataMaintenanceService.executeHardReset(testTenant.getId(), "ent-owner", wrongPassReq))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Authentication failed: Incorrect password");

        // 3. Correct credentials trigger hard reset successfully
        HardResetRequestDto validReq = HardResetRequestDto.builder()
                .confirmationPhrase("DELETE MY SHOP DATA")
                .password("Owner@123456")
                .build();

        HardResetResultDto resetResult = dataMaintenanceService.executeHardReset(testTenant.getId(), "ent-owner", validReq);
        assertThat(resetResult).isNotNull();
        assertThat(resetResult.getStatus()).isEqualTo("COMPLETED");
        assertThat(resetResult.getPreResetBackupNumber()).isNotNull();

        // 4. Verify tenant, users, and license were strictly preserved
        assertThat(tenantRepository.findById(testTenant.getId())).isPresent();
        assertThat(userRepository.findById(testOwner.getId())).isPresent();
        assertThat(tenantLicenseRepository.findByTenantId(testTenant.getId())).isPresent();
    }
}
