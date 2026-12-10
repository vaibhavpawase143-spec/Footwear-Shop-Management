package com.footwear.saas;

import com.footwear.saas.modules.auth.entity.Role;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.RoleRepository;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.auth.service.LocalEmailService;
import com.footwear.saas.modules.reports.dto.ScheduledReportExecutionResultDto;
import com.footwear.saas.modules.reports.entity.ScheduledReport;
import com.footwear.saas.modules.reports.repository.ScheduledReportRepository;
import com.footwear.saas.modules.reports.service.ScheduledReportExecutionService;
import com.footwear.saas.modules.reports.service.ScheduledReportLockManager;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
public class ScheduledReportPostgresIntegrationTest {

    @Autowired
    private ScheduledReportRepository scheduledReportRepository;

    @Autowired
    private ScheduledReportExecutionService executionService;

    @Autowired
    private ScheduledReportLockManager lockManager;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private LocalEmailService localEmailService;

    @Autowired
    private EntityManager entityManager;

    private Tenant testTenant;
    private User testOwner;
    private UserPrincipal ownerPrincipal;

    @BeforeEach
    void setUp() {
        localEmailService.clearDispatches();

        String tenantId = "pg-sched-tenant-1";
        testTenant = tenantRepository.findById(tenantId).orElseGet(() ->
                tenantRepository.save(Tenant.builder()
                        .id(tenantId)
                        .name("PG Scheduled Test Tenant")
                        .subdomain("sched-1")
                        .status("ACTIVE")
                        .currency("INR")
                        .build()));

        Role ownerRole = roleRepository.findByName("ROLE_SHOP_OWNER").orElseGet(() ->
                roleRepository.save(Role.builder().name("ROLE_SHOP_OWNER").description("Shop Owner").build()));

        testOwner = userRepository.findByTenantIdAndUsername(tenantId, "sched_owner").orElseGet(() ->
                userRepository.save(User.builder()
                        .tenantId(tenantId)
                        .username("sched_owner")
                        .email("sched_owner_" + UUID.randomUUID().toString().substring(0, 6) + "@test.com")
                        .firstName("Schedule")
                        .lastName("Owner")
                        .passwordHash("hash")
                        .isActive(true)
                        .roles(Set.of(ownerRole))
                        .build()));

        ownerPrincipal = UserPrincipal.create(testOwner);
    }

    @Test
    @DisplayName("PostgreSQL Integration: Due schedule repository lookup finds active due schedules accurately")
    void testDueScheduleLookup_Postgres() {
        Instant past = Instant.now().minusSeconds(3600);
        Instant future = Instant.now().plusSeconds(3600);

        ScheduledReport dueReport = scheduledReportRepository.save(ScheduledReport.builder()
                .tenantId(testTenant.getId())
                .reportName("Sales Overview Due")
                .frequency("DAILY")
                .deliveryTimeIst("09:00")
                .recipientEmail("due@store.com")
                .exportFormat("PDF")
                .isActive(true)
                .nextRunAt(past)
                .lastStatus("PENDING")
                .createdBy("sched_owner")
                .build());

        ScheduledReport futureReport = scheduledReportRepository.save(ScheduledReport.builder()
                .tenantId(testTenant.getId())
                .reportName("Sales Overview Future")
                .frequency("DAILY")
                .deliveryTimeIst("09:00")
                .recipientEmail("future@store.com")
                .exportFormat("PDF")
                .isActive(true)
                .nextRunAt(future)
                .lastStatus("PENDING")
                .createdBy("sched_owner")
                .build());

        try {
            List<ScheduledReport> dueList = scheduledReportRepository.findByIsActiveTrueAndNextRunAtLessThanEqual(Instant.now());
            assertThat(dueList).extracting(ScheduledReport::getId).contains(dueReport.getId());
            assertThat(dueList).extracting(ScheduledReport::getId).doesNotContain(futureReport.getId());
        } finally {
            scheduledReportRepository.delete(dueReport);
            scheduledReportRepository.delete(futureReport);
        }
    }

    @Test
    @DisplayName("PostgreSQL Concurrency: Advisory lock prevents concurrent execution across competing threads")
    void testPostgresAdvisoryLock_ConcurrencySafety() throws Exception {
        ScheduledReport schedule = scheduledReportRepository.save(ScheduledReport.builder()
                .tenantId(testTenant.getId())
                .reportName("Concurrent Test Schedule")
                .frequency("DAILY")
                .deliveryTimeIst("09:00")
                .recipientEmail("concurrent@store.com")
                .exportFormat("PDF")
                .isActive(true)
                .nextRunAt(Instant.now().minusSeconds(60))
                .lastStatus("PENDING")
                .createdBy("sched_owner")
                .build());

        Long scheduleId = schedule.getId();
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch lockAcquiredLatch = new CountDownLatch(1);
        CountDownLatch finishLatch = new CountDownLatch(1);

        try {
            // Worker 1 acquires the lock and holds it
            Future<Boolean> worker1Future = executor.submit(() -> {
                try (ScheduledReportLockManager.LockHandle lock = lockManager.tryAcquireLock(scheduleId)) {
                    if (lock.isAcquired()) {
                        lockAcquiredLatch.countDown();
                        // Hold lock until Worker 2 has attempted
                        finishLatch.await(5, TimeUnit.SECONDS);
                        return true;
                    }
                    return false;
                }
            });

            // Wait until Worker 1 has acquired the lock
            boolean acquiredByWorker1 = lockAcquiredLatch.await(5, TimeUnit.SECONDS);
            assertThat(acquiredByWorker1).isTrue();

            // Worker 2 attempts to acquire the lock concurrently on the same schedule
            Future<Boolean> worker2Future = executor.submit(() -> {
                try (ScheduledReportLockManager.LockHandle lock = lockManager.tryAcquireLock(scheduleId)) {
                    return lock.isAcquired();
                }
            });

            // Worker 2 must NOT acquire the lock
            boolean acquiredByWorker2 = worker2Future.get(5, TimeUnit.SECONDS);
            assertThat(acquiredByWorker2).isFalse();

            // Release Worker 1
            finishLatch.countDown();
            assertThat(worker1Future.get(5, TimeUnit.SECONDS)).isTrue();

            // After Worker 1 has released the lock, Worker 3 can now acquire it
            try (ScheduledReportLockManager.LockHandle lock3 = lockManager.tryAcquireLock(scheduleId)) {
                assertThat(lock3.isAcquired()).isTrue();
            }

        } finally {
            executor.shutdownNow();
            scheduledReportRepository.delete(schedule);
        }
    }

    @Test
    @DisplayName("PostgreSQL End-to-End: Manual run-now generates report, dispatches attachment, and updates status to SUCCESS")
    void testExecuteScheduleNow_EndToEnd_Postgres() {
        ScheduledReport schedule = scheduledReportRepository.save(ScheduledReport.builder()
                .tenantId(testTenant.getId())
                .reportName("Sales Overview Test")
                .frequency("DAILY")
                .deliveryTimeIst("09:00")
                .recipientEmail("recipient@store.com")
                .exportFormat("PDF")
                .isActive(true)
                .nextRunAt(Instant.now().minusSeconds(120))
                .lastStatus("PENDING")
                .createdBy("sched_owner")
                .build());

        try {
            ScheduledReportExecutionResultDto result = executionService.executeScheduleNow(schedule.getId(), ownerPrincipal);

            assertThat(result).isNotNull();
            assertThat(result.getStatus()).isEqualTo("SUCCESS");
            assertThat(result.getRecipientEmail()).isEqualTo("recipient@store.com");

            // Verify email dispatch with attachment
            var dispatched = localEmailService.getLastDispatchedReportEmail("recipient@store.com");
            assertThat(dispatched).isNotNull();
            assertThat(dispatched.attachmentFilename()).startsWith("report_sales_");
            assertThat(dispatched.attachmentFilename()).endsWith(".pdf");
            assertThat(dispatched.attachmentContentType()).isEqualTo("application/pdf");
            assertThat(dispatched.attachmentBytes()).isNotEmpty();

            // Verify PostgreSQL persisted state
            ScheduledReport updated = scheduledReportRepository.findById(schedule.getId()).orElseThrow();
            assertThat(updated.getLastStatus()).isEqualTo("SUCCESS");
            assertThat(updated.getLastRunAt()).isNotNull();
            assertThat(updated.getLastError()).isNull();
            assertThat(updated.getNextRunAt()).isAfter(Instant.now());

        } finally {
            scheduledReportRepository.delete(schedule);
        }
    }

    @Test
    @DisplayName("PostgreSQL Allowlist: Schedule for PURCHASES executes with SUCCESS status (V30 Purchase Module)")
    void testExecuteScheduleNow_PurchasesCategory_Supported_Postgres() {
        ScheduledReport schedule = scheduledReportRepository.save(ScheduledReport.builder()
                .tenantId(testTenant.getId())
                .reportName("Monthly Purchases Register")
                .frequency("MONTHLY")
                .deliveryTimeIst("09:00")
                .recipientEmail("purchases_test@store.com")
                .exportFormat("EXCEL")
                .isActive(true)
                .nextRunAt(Instant.now().minusSeconds(120))
                .lastStatus("PENDING")
                .createdBy("sched_owner")
                .build());

        try {
            ScheduledReportExecutionResultDto result = executionService.executeScheduleNow(schedule.getId(), ownerPrincipal);

            assertThat(result).isNotNull();
            assertThat(result.getStatus()).isEqualTo("SUCCESS");

            var dispatched = localEmailService.getLastDispatchedReportEmail("purchases_test@store.com");
            assertThat(dispatched).isNotNull();

            ScheduledReport updated = scheduledReportRepository.findById(schedule.getId()).orElseThrow();
            assertThat(updated.getLastStatus()).isEqualTo("SUCCESS");
            assertThat(updated.getNextRunAt()).isAfter(Instant.now());

        } finally {
            scheduledReportRepository.delete(schedule);
        }
    }
}
