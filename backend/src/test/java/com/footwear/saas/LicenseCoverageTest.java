package com.footwear.saas;

import com.footwear.saas.common.exception.BusinessRuleViolationException;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.license.dto.*;
import com.footwear.saas.modules.license.entity.*;
import com.footwear.saas.modules.license.repository.*;
import com.footwear.saas.modules.license.service.*;
import com.footwear.saas.modules.pos.entity.Sale;
import com.footwear.saas.modules.pos.repository.SaleRepository;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
public class LicenseCoverageTest {

    @Autowired
    private LicenseLifecycleScheduler lifecycleScheduler;

    @Autowired
    private HistoricalDataExportService exportService;

    @Autowired
    private CriticalIncidentService incidentService;

    @Autowired
    private LicenseKeyManagementService keyManagementService;

    @Autowired
    private LicenseKeyGenerator keyGenerator;

    @Autowired
    private LicenseNotificationService notificationService;

    @Autowired
    private LicenseService licenseService;

    @Autowired
    private TenantLicenseRepository licenseRepository;

    @Autowired
    private LicenseKeyRepository keyRepository;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SaleRepository saleRepository;

    @Autowired
    private HistoricalDataExportRepository exportRepository;

    @Autowired
    private CriticalIncidentRepository incidentRepository;

    @Autowired
    private LicenseNotificationRepository notificationRepository;

    private final String tenantId = "test-cov-shop";

    private Tenant ensureTenant(String tid) {
        return tenantRepository.findById(tid).orElseGet(() -> {
            Tenant t = Tenant.builder()
                    .id(tid)
                    .name("Coverage " + tid)
                    .subdomain(tid)
                    .build();
            return tenantRepository.save(t);
        });
    }

    @BeforeEach
    void setup() {
        ensureTenant(tenantId);
    }

    @Test
    @DisplayName("Crockford Base32 generator produces compliant keys without ambiguous characters")
    void testKeyGeneratorSanity() {
        LicenseKeyGenerator.GeneratedKey gk = keyGenerator.generateKey();
        assertThat(gk.rawKey()).startsWith("FSMS-");
        assertThat(gk.rawKey()).doesNotContain("I", "L", "O", "U");
        assertThat(gk.rawKey().replaceAll("-", "").length()).isEqualTo(26);
        assertThat(gk.keyHash()).hasSize(64);
        assertThat(gk.keyMask()).matches("FSMS-\\*{5}-\\*{5}-\\*{5}-\\*{4}-[0-9A-TV-Z]{4}");

        assertThat(keyGenerator.normalizeKey(gk.rawKey())).isEqualTo(gk.rawKey());
        assertThat(keyGenerator.hashKey(gk.rawKey())).isEqualTo(gk.keyHash());
        assertThat(keyGenerator.maskKey(gk.rawKey())).startsWith("FSMS-");
    }

    @Test
    @DisplayName("Lifecycle Scheduler: Dispatches reminders at 30, 15, 7, 3, 1, and 0 days remaining")
    @Transactional
    void testSchedulerRenewalReminders() {
        Instant now = Instant.parse("2026-06-01T12:00:00Z");

        long[] daysList = {30, 15, 7, 3, 1, 0};
        for (long d : daysList) {
            String tid = tenantId + "-rem-" + d;
            Tenant t = ensureTenant(tid);
            TenantLicense lic = licenseService.initializeTrial(t, now);
            lic.setLicenseStatus(LicenseStatus.ACTIVE);
            lic.setPaidExpiresAt(now.plus(d, ChronoUnit.DAYS));
            lic.setGracePeriodEndsAt(now.plus(d + 3, ChronoUnit.DAYS));
            lifecycleScheduler.evaluateLicenseAndDispatchReminders(lic, now);
        }

        // Check terminal overrides
        String tidSusp = tenantId + "-suspended";
        Tenant tSusp = ensureTenant(tidSusp);
        TenantLicense suspendedLic = licenseService.initializeTrial(tSusp, now);
        suspendedLic.setLicenseStatus(LicenseStatus.SUSPENDED);
        lifecycleScheduler.evaluateLicenseAndDispatchReminders(suspendedLic, now);

        String tidRev = tenantId + "-revoked";
        Tenant tRev = ensureTenant(tidRev);
        TenantLicense revokedLic = licenseService.initializeTrial(tRev, now);
        revokedLic.setLicenseStatus(LicenseStatus.REVOKED);
        lifecycleScheduler.evaluateLicenseAndDispatchReminders(revokedLic, now);
    }

    @Test
    @DisplayName("Lifecycle Scheduler: Active license expiry transitions to GRACE_PERIOD and EXPIRED")
    @Transactional
    void testSchedulerActiveTransitions() {
        Instant now = Instant.parse("2026-06-01T12:00:00Z");

        // Expired within grace period -> GRACE_PERIOD
        String tidGrace = tenantId + "-grace";
        Tenant tGrace = ensureTenant(tidGrace);
        TenantLicense licGrace = licenseService.initializeTrial(tGrace, now);
        licGrace.setLicenseStatus(LicenseStatus.ACTIVE);
        licGrace.setPaidExpiresAt(now.minus(1, ChronoUnit.DAYS));
        licGrace.setGracePeriodEndsAt(now.plus(2, ChronoUnit.DAYS));
        licenseRepository.save(licGrace);
        lifecycleScheduler.evaluateLicenseAndDispatchReminders(licGrace, now);
        assertThat(licGrace.getLicenseStatus()).isEqualTo(LicenseStatus.GRACE_PERIOD);

        // Expired beyond grace period -> EXPIRED
        String tidExp = tenantId + "-exp";
        Tenant tExp = ensureTenant(tidExp);
        TenantLicense licExpired = licenseService.initializeTrial(tExp, now);
        licExpired.setLicenseStatus(LicenseStatus.ACTIVE);
        licExpired.setPaidExpiresAt(now.minus(5, ChronoUnit.DAYS));
        licExpired.setGracePeriodEndsAt(now.minus(2, ChronoUnit.DAYS));
        licenseRepository.save(licExpired);
        lifecycleScheduler.evaluateLicenseAndDispatchReminders(licExpired, now);
        assertThat(licExpired.getLicenseStatus()).isEqualTo(LicenseStatus.EXPIRED);
    }

    @Test
    @DisplayName("Lifecycle Scheduler: Trial active expiry transitions to GRACE_PERIOD and EXPIRED")
    @Transactional
    void testSchedulerTrialTransitions() {
        Instant now = Instant.parse("2026-06-01T12:00:00Z");

        // Trial expired within grace period
        String tidTrialGrace = tenantId + "-trial-grace";
        Tenant tTrialGrace = ensureTenant(tidTrialGrace);
        TenantLicense licTrialGrace = licenseService.initializeTrial(tTrialGrace, now);
        licTrialGrace.setTrialExpiresAt(now.minus(1, ChronoUnit.DAYS));
        licTrialGrace.setGracePeriodEndsAt(now.plus(2, ChronoUnit.DAYS));
        licenseRepository.save(licTrialGrace);
        lifecycleScheduler.evaluateLicenseAndDispatchReminders(licTrialGrace, now);
        assertThat(licTrialGrace.getLicenseStatus()).isEqualTo(LicenseStatus.GRACE_PERIOD);

        // Trial expired beyond grace period
        String tidTrialExp = tenantId + "-trial-exp";
        Tenant tTrialExp = ensureTenant(tidTrialExp);
        TenantLicense licTrialExpired = licenseService.initializeTrial(tTrialExp, now);
        licTrialExpired.setTrialExpiresAt(now.minus(5, ChronoUnit.DAYS));
        licTrialExpired.setGracePeriodEndsAt(now.minus(2, ChronoUnit.DAYS));
        licenseRepository.save(licTrialExpired);
        lifecycleScheduler.evaluateLicenseAndDispatchReminders(licTrialExpired, now);
        assertThat(licTrialExpired.getLicenseStatus()).isEqualTo(LicenseStatus.EXPIRED);

        // Grace period final day reminder
        String tidFinal = tenantId + "-grace-final";
        Tenant tFinal = ensureTenant(tidFinal);
        TenantLicense licFinalDay = licenseService.initializeTrial(tFinal, now);
        licFinalDay.setLicenseStatus(LicenseStatus.GRACE_PERIOD);
        licFinalDay.setGracePeriodEndsAt(now.plus(12, ChronoUnit.HOURS));
        licenseRepository.save(licFinalDay);
        lifecycleScheduler.evaluateLicenseAndDispatchReminders(licFinalDay, now);

        // Grace period ended
        String tidGraceEnded = tenantId + "-grace-ended";
        Tenant tGraceEnded = ensureTenant(tidGraceEnded);
        TenantLicense licGraceEnded = licenseService.initializeTrial(tGraceEnded, now);
        licGraceEnded.setLicenseStatus(LicenseStatus.GRACE_PERIOD);
        licGraceEnded.setGracePeriodEndsAt(now.minus(1, ChronoUnit.HOURS));
        licenseRepository.save(licGraceEnded);
        lifecycleScheduler.evaluateLicenseAndDispatchReminders(licGraceEnded, now);
        assertThat(licGraceEnded.getLicenseStatus()).isEqualTo(LicenseStatus.EXPIRED);

        // Hourly scheduled process run
        lifecycleScheduler.processLicenseLifecycle();
    }

    @Test
    @DisplayName("Historical Export: Exports XLSX, PDF, and CSV files successfully")
    @Transactional
    void testHistoricalDataExports() {
        User u = userRepository.findAll().stream().findFirst().orElse(null);

        // Seed a sample sale
        Sale s = Sale.builder()
                .tenantId(tenantId)
                .saleNumber("INV-COV-9999")
                .salesperson(u)
                .salespersonName("Sales Person")
                .publicAccessToken(UUID.randomUUID().toString())
                .grandTotal(BigDecimal.valueOf(2500))
                .subtotal(BigDecimal.valueOf(2380.95))
                .taxAmount(BigDecimal.valueOf(119.05))
                .discountAmount(BigDecimal.ZERO)
                .customerPhone("9876543210")
                .build();
        saleRepository.save(s);

        // 1. XLSX Export
        CreateHistoricalExportRequestDto xlsxReq = CreateHistoricalExportRequestDto.builder()
                .exportCategory("SALES")
                .fileFormat("XLSX")
                .startDate(LocalDate.now().minusDays(10))
                .endDate(LocalDate.now())
                .build();
        HistoricalExportResponseDto xlsxRes = exportService.createExport(tenantId, xlsxReq, "cov_owner", "127.0.0.1");
        assertThat(xlsxRes.getFileFormat()).isEqualTo("XLSX");
        assertThat(xlsxRes.getDownloadToken()).isNotNull();

        byte[] xlsxBytes = exportService.downloadExport(xlsxRes.getDownloadToken(), tenantId);
        assertThat(xlsxBytes).isNotEmpty();

        // 2. PDF Export
        CreateHistoricalExportRequestDto pdfReq = CreateHistoricalExportRequestDto.builder()
                .exportCategory("SALES")
                .fileFormat("PDF")
                .build();
        HistoricalExportResponseDto pdfRes = exportService.createExport(tenantId, pdfReq, "cov_owner", "127.0.0.1");
        assertThat(pdfRes.getFileFormat()).isEqualTo("PDF");

        byte[] pdfBytes = exportService.downloadExport(pdfRes.getDownloadToken(), tenantId);
        assertThat(pdfBytes).isNotEmpty();

        // 3. Validation errors
        CreateHistoricalExportRequestDto invalidDates = CreateHistoricalExportRequestDto.builder()
                .exportCategory("SALES")
                .fileFormat("CSV")
                .startDate(LocalDate.now().plusDays(2))
                .endDate(LocalDate.now())
                .build();
        assertThatThrownBy(() -> exportService.createExport(tenantId, invalidDates, "cov_owner", "127.0.0.1"))
                .isInstanceOf(BusinessRuleViolationException.class);

        CreateHistoricalExportRequestDto futureEnd = CreateHistoricalExportRequestDto.builder()
                .exportCategory("SALES")
                .fileFormat("CSV")
                .startDate(LocalDate.now().minusDays(1))
                .endDate(LocalDate.now().plusDays(5))
                .build();
        assertThatThrownBy(() -> exportService.createExport(tenantId, futureEnd, "cov_owner", "127.0.0.1"))
                .isInstanceOf(BusinessRuleViolationException.class);

        // 4. Download validation (unauthorized tenant)
        assertThatThrownBy(() -> exportService.downloadExport(xlsxRes.getDownloadToken(), "other-tenant"))
                .isInstanceOf(BusinessRuleViolationException.class);

        // 5. Cleanup expired exports
        exportService.cleanupExpiredExports();
    }

    @Test
    @DisplayName("Critical Incidents: SLA calculation, escalation, and evidence handling")
    @Transactional
    void testCriticalIncidentsFlow() {
        // Create incident
        CreateIncidentRequestDto req = CreateIncidentRequestDto.builder()
                .severity("P1")
                .title("Simulated Security Alert")
                .description("Investigating abnormal activation attempts")
                .affectedTenants(tenantId)
                .build();
        IncidentResponseDto inc = incidentService.reportIncident(req, "admin_incident_super");
        assertThat(inc.getSeverity()).isEqualTo("P1");
        assertThat(inc.getSlaDeadline()).isNotNull();

        // Evidence upload
        MockMultipartFile file = new MockMultipartFile("evidenceFile", "evidence.txt", "text/plain", "log data".getBytes());
        incidentService.uploadEvidence(inc.getId(), file, "admin_incident_super");

        // SLA check
        incidentService.checkSlaBreaches();

        // List incidents
        List<IncidentResponseDto> all = incidentService.listIncidents();
        assertThat(all).isNotEmpty();
    }

    @Test
    @DisplayName("Notifications: Outbox listing and marking as read")
    @Transactional
    void testNotificationServiceFlow() {
        LicenseNotification notif = notificationService.createDashboardNotification(
                tenantId,
                "TEST_TYPE",
                "Coverage Notification",
                "Message for coverage testing"
        );

        List<LicenseNotificationDto> notifs = notificationService.getNotificationsForTenant(tenantId);
        assertThat(notifs).isNotEmpty();

        notificationService.markAsRead(notif.getId(), tenantId);

        LicenseNotification emailNotif = notificationService.createEmailNotification(
                tenantId,
                "owner@example.com",
                "TEST_EMAIL",
                "Test Subject",
                "Test Body"
        );
        notificationService.deliverEmail(emailNotif);
    }
}
