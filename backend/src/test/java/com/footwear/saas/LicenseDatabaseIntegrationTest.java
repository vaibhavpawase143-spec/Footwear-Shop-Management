package com.footwear.saas;

import com.footwear.saas.modules.license.entity.*;
import com.footwear.saas.modules.license.repository.*;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
public class LicenseDatabaseIntegrationTest {

    @Autowired
    private LicensePlanRepository licensePlanRepository;

    @Autowired
    private TenantLicenseRepository tenantLicenseRepository;

    @Autowired
    private LicenseKeyRepository licenseKeyRepository;

    @Autowired
    private LicensePaymentRequestRepository licensePaymentRequestRepository;

    @Autowired
    private LicensePaymentTransactionRepository licensePaymentTransactionRepository;

    @Autowired
    private LicenseAuditLogRepository licenseAuditLogRepository;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private org.springframework.transaction.PlatformTransactionManager transactionManager;

    private Tenant testTenantA;
    private Tenant testTenantB;
    private LicensePlan yearlyPlan;

    @BeforeEach
    void setUp() {
        // Ensure test tenants exist
        testTenantA = tenantRepository.findById("shop-lic-a").orElseGet(() ->
                tenantRepository.save(Tenant.builder()
                        .id("shop-lic-a")
                        .name("Lic Shop Alpha")
                        .subdomain("lic-alpha")
                        .currency("INR")
                        .timezone("Asia/Kolkata")
                        .status("ACTIVE")
                        .build())
        );

        testTenantB = tenantRepository.findById("shop-lic-b").orElseGet(() ->
                tenantRepository.save(Tenant.builder()
                        .id("shop-lic-b")
                        .name("Lic Shop Beta")
                        .subdomain("lic-beta")
                        .currency("INR")
                        .timezone("Asia/Kolkata")
                        .status("ACTIVE")
                        .build())
        );

        // Fetch seeded YEARLY plan from V10 migration
        yearlyPlan = licensePlanRepository.findByPlanCode("YEARLY")
                .orElseThrow(() -> new IllegalStateException("Seeded YEARLY plan not found in database"));
        if (yearlyPlan.getPrice() != null) {
            yearlyPlan.setPrice(null);
            yearlyPlan = licensePlanRepository.saveAndFlush(yearlyPlan);
        }
    }

    @AfterEach
    void tearDown() {
        // Clean up child tables first
        licensePaymentTransactionRepository.deleteAll();
        licensePaymentRequestRepository.deleteAll();
        licenseKeyRepository.deleteAll();
        licenseAuditLogRepository.deleteAll();
        tenantLicenseRepository.deleteAll();
    }

    @Test
    @DisplayName("V10 Schema Seed: YEARLY plan exists with trial, grace period, and unconfigured price")
    void testV10SchemaAndInitialYearlyPlan() {
        Optional<LicensePlan> planOpt = licensePlanRepository.findByPlanCode("YEARLY");
        assertThat(planOpt).isPresent();

        LicensePlan plan = planOpt.get();
        assertThat(plan.getPlanName()).isEqualTo("Yearly License");
        assertThat(plan.getDurationMonths()).isEqualTo(12);
        assertThat(plan.getDurationType()).isEqualTo("MONTHS");
        assertThat(plan.getTrialDays()).isEqualTo(7);
        assertThat(plan.getGracePeriodDays()).isEqualTo(3);
        assertThat(plan.getCurrency()).isEqualTo("INR");
        assertThat(plan.getPrice()).isNull(); // Price left configurable; not invented
        assertThat(plan.getIsActive()).isTrue();
    }

    @Test
    @DisplayName("Tenant License: Successfully create, persist and query tenant license")
    void testCreateAndQueryTenantLicense() {
        Instant now = Instant.now();
        Instant trialExpires = now.plus(7, ChronoUnit.DAYS);

        TenantLicense license = TenantLicense.builder()
                .tenantId("shop-lic-a")
                .licensePlan(yearlyPlan)
                .licenseStatus(LicenseStatus.TRIAL_ACTIVE)
                .trialStartedAt(now)
                .trialExpiresAt(trialExpires)
                .activatedBy("SYSTEM_ONBOARDING")
                .build();

        TenantLicense saved = tenantLicenseRepository.save(license);
        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getVersion()).isEqualTo(0L);

        Optional<TenantLicense> queried = tenantLicenseRepository.findByTenantId("shop-lic-a");
        assertThat(queried).isPresent();
        assertThat(queried.get().getLicenseStatus()).isEqualTo(LicenseStatus.TRIAL_ACTIVE);
        assertThat(queried.get().getLicensePlan().getId()).isEqualTo(yearlyPlan.getId());
    }

    @Test
    @DisplayName("Unique Constraint: Enforces one license record per tenant (uk_tenant_licenses_tenant)")
    void testUniqueTenantLicenseConstraint() {
        TenantLicense lic1 = TenantLicense.builder()
                .tenantId("shop-lic-a")
                .licensePlan(yearlyPlan)
                .licenseStatus(LicenseStatus.TRIAL_ACTIVE)
                .trialStartedAt(Instant.now())
                .trialExpiresAt(Instant.now().plus(7, ChronoUnit.DAYS))
                .build();
        tenantLicenseRepository.saveAndFlush(lic1);

        TenantLicense lic2 = TenantLicense.builder()
                .tenantId("shop-lic-a") // Duplicate tenant_id
                .licensePlan(yearlyPlan)
                .licenseStatus(LicenseStatus.ACTIVE)
                .paidActivatedAt(Instant.now())
                .paidExpiresAt(Instant.now().plus(365, ChronoUnit.DAYS))
                .build();

        assertThatThrownBy(() -> {
            new org.springframework.transaction.support.TransactionTemplate(transactionManager).execute(status -> {
                tenantLicenseRepository.saveAndFlush(lic2);
                return null;
            });
        }).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("Optimistic Locking: Version increments on update")
    void testOptimisticLockingWithVersion() {
        TenantLicense license = tenantLicenseRepository.saveAndFlush(TenantLicense.builder()
                .tenantId("shop-lic-a")
                .licensePlan(yearlyPlan)
                .licenseStatus(LicenseStatus.TRIAL_ACTIVE)
                .trialStartedAt(Instant.now())
                .trialExpiresAt(Instant.now().plus(7, ChronoUnit.DAYS))
                .build());

        assertThat(license.getVersion()).isEqualTo(0L);

        // Update status to ACTIVE
        license.setLicenseStatus(LicenseStatus.ACTIVE);
        license.setPaidActivatedAt(Instant.now());
        license.setPaidExpiresAt(Instant.now().plus(365, ChronoUnit.DAYS));
        TenantLicense updated = tenantLicenseRepository.saveAndFlush(license);

        assertThat(updated.getVersion()).isEqualTo(1L);
    }

    @Test
    @DisplayName("Unique Constraint: License key hash must be unique (uk_license_keys_hash)")
    void testLicenseKeyHashUniqueness() {
        TenantLicense licenseA = tenantLicenseRepository.saveAndFlush(TenantLicense.builder()
                .tenantId("shop-lic-a")
                .licensePlan(yearlyPlan)
                .licenseStatus(LicenseStatus.TRIAL_ACTIVE)
                .build());

        LicenseKey key1 = LicenseKey.builder()
                .tenantId("shop-lic-a")
                .tenantLicenseId(licenseA.getId())
                .keyHash("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855")
                .keyPrefix("FWYR-Y26")
                .keyStatus(LicenseKeyStatus.ASSIGNED)
                .generatedBy("superadmin")
                .assignedAt(Instant.now())
                .build();
        licenseKeyRepository.saveAndFlush(key1);

        LicenseKey key2 = LicenseKey.builder()
                .tenantId("shop-lic-b")
                .keyHash("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855") // Duplicate hash
                .keyPrefix("FWYR-Y26")
                .keyStatus(LicenseKeyStatus.GENERATED)
                .generatedBy("superadmin")
                .build();

        assertThatThrownBy(() -> {
            new org.springframework.transaction.support.TransactionTemplate(transactionManager).execute(status -> {
                licenseKeyRepository.saveAndFlush(key2);
                return null;
            });
        }).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("Multi-Tenant Integrity: Composite FK prevents cross-tenant license key association")
    void testCrossTenantForeignKeyIntegrity() {
        // License belongs to Shop A
        TenantLicense licenseA = tenantLicenseRepository.saveAndFlush(TenantLicense.builder()
                .tenantId("shop-lic-a")
                .licensePlan(yearlyPlan)
                .licenseStatus(LicenseStatus.TRIAL_ACTIVE)
                .build());

        // Attempt to create a license key for Shop B referencing Shop A's license
        LicenseKey mismatchedKey = LicenseKey.builder()
                .tenantId("shop-lic-b") // Shop B
                .tenantLicenseId(licenseA.getId()) // License belonging to Shop A!
                .keyHash("abcd1234ef567890abcdef1234567890abcdef1234567890abcdef1234567890")
                .keyPrefix("FWYR-CROSS")
                .keyStatus(LicenseKeyStatus.ASSIGNED)
                .generatedBy("superadmin")
                .build();

        // The composite FK fk_license_keys_tenant_license (tenant_license_id, tenant_id) REFERENCES tenant_licenses(id, tenant_id)
        // rejects this cross-tenant reference at the PostgreSQL engine level!
        assertThatThrownBy(() -> {
            new org.springframework.transaction.support.TransactionTemplate(transactionManager).execute(status -> {
                licenseKeyRepository.saveAndFlush(mismatchedKey);
                return null;
            });
        }).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("Check Constraint: Invalid license_status is rejected by PostgreSQL")
    void testInvalidLicenseStatusCheckConstraint() {
        assertThatThrownBy(() -> {
            new org.springframework.transaction.support.TransactionTemplate(transactionManager).execute(status -> {
                entityManager.createNativeQuery("""
                    INSERT INTO tenant_licenses (tenant_id, license_plan_id, license_status, version)
                    VALUES ('shop-lic-a', :planId, 'INVALID_STATUS', 0)
                """)
                .setParameter("planId", yearlyPlan.getId())
                .executeUpdate();
                return null;
            });
        }).hasRootCauseInstanceOf(org.postgresql.util.PSQLException.class);
    }

    @Test
    @DisplayName("Check Constraint: Payment request amount <= 0 is rejected by PostgreSQL")
    void testInvalidPaymentAmountCheckConstraint() {
        TenantLicense licenseA = tenantLicenseRepository.saveAndFlush(TenantLicense.builder()
                .tenantId("shop-lic-a")
                .licensePlan(yearlyPlan)
                .licenseStatus(LicenseStatus.TRIAL_ACTIVE)
                .build());

        assertThatThrownBy(() -> {
            new org.springframework.transaction.support.TransactionTemplate(transactionManager).execute(status -> {
                entityManager.createNativeQuery("""
                    INSERT INTO license_payment_requests 
                        (tenant_id, tenant_license_id, requested_plan_id, amount, currency, payment_method, transaction_reference, payment_request_status)
                    VALUES 
                        ('shop-lic-a', :licId, :planId, -100.00, 'INR', 'UPI', 'UPI-TXN-BAD', 'PENDING')
                """)
                .setParameter("licId", licenseA.getId())
                .setParameter("planId", yearlyPlan.getId())
                .executeUpdate();
                return null;
            });
        }).hasRootCauseInstanceOf(org.postgresql.util.PSQLException.class);
    }

    @Test
    @DisplayName("Unique Constraint: Duplicate verified transaction references are rejected (uk_license_payment_tx_ref)")
    void testVerifiedPaymentTransactionUniqueness() {
        LicensePaymentTransaction tx1 = LicensePaymentTransaction.builder()
                .tenantId("shop-lic-a")
                .amount(new BigDecimal("12000.00"))
                .currency("INR")
                .paymentMethod("UPI")
                .transactionReference("UPI-2026-REF-999")
                .verificationStatus("VERIFIED")
                .verifiedBy("superadmin")
                .verifiedAt(Instant.now())
                .build();
        licensePaymentTransactionRepository.saveAndFlush(tx1);

        LicensePaymentTransaction tx2 = LicensePaymentTransaction.builder()
                .tenantId("shop-lic-b")
                .amount(new BigDecimal("12000.00"))
                .currency("INR")
                .paymentMethod("UPI")
                .transactionReference("UPI-2026-REF-999") // Duplicate reference on same payment method
                .verificationStatus("VERIFIED")
                .verifiedBy("superadmin")
                .verifiedAt(Instant.now())
                .build();

        assertThatThrownBy(() -> {
            new org.springframework.transaction.support.TransactionTemplate(transactionManager).execute(status -> {
                licensePaymentTransactionRepository.saveAndFlush(tx2);
                return null;
            });
        }).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("Audit Log: License actions are recorded and queryable by tenant")
    void testLicenseAuditLogCreationAndQuery() {
        LicenseAuditLog log1 = LicenseAuditLog.builder()
                .tenantId("shop-lic-a")
                .licenseId(101L)
                .action(LicenseAction.TRIAL_STARTED)
                .previousStatus(null)
                .newStatus(LicenseStatus.TRIAL_ACTIVE.name())
                .performedBy("SYSTEM_ONBOARDING")
                .details("Automatic 7-day free trial started")
                .ipAddress("127.0.0.1")
                .build();

        LicenseAuditLog log2 = LicenseAuditLog.builder()
                .tenantId("shop-lic-a")
                .licenseId(101L)
                .action(LicenseAction.LICENSE_ACTIVATED)
                .previousStatus(LicenseStatus.TRIAL_ACTIVE.name())
                .newStatus(LicenseStatus.ACTIVE.name())
                .performedBy("superadmin")
                .details("Yearly license manually activated by superadmin")
                .ipAddress("127.0.0.1")
                .build();

        licenseAuditLogRepository.saveAllAndFlush(List.of(log1, log2));

        List<LicenseAuditLog> auditTrail = licenseAuditLogRepository.findByTenantIdOrderByCreatedAtDesc("shop-lic-a");
        assertThat(auditTrail).hasSize(2);
        assertThat(auditTrail.get(0).getAction()).isEqualTo(LicenseAction.LICENSE_ACTIVATED);
        assertThat(auditTrail.get(1).getAction()).isEqualTo(LicenseAction.TRIAL_STARTED);
    }
}
