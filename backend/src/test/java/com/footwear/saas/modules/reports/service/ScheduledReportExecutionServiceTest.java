package com.footwear.saas.modules.reports.service;

import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.auth.service.EmailService;
import com.footwear.saas.modules.reports.dto.ScheduledReportExecutionResultDto;
import com.footwear.saas.modules.reports.entity.ScheduledReport;
import com.footwear.saas.modules.reports.export.ReportExportService;
import com.footwear.saas.modules.reports.export.ReportSecurityEvaluator;
import com.footwear.saas.modules.reports.repository.ScheduledReportRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ScheduledReportExecutionServiceTest {

    @Mock private ScheduledReportRepository scheduledReportRepository;
    @Mock private ReportExportService reportExportService;
    @Mock private EmailService emailService;
    @Mock private ScheduledReportLockManager lockManager;
    @Mock private UserRepository userRepository;
    @Mock private ReportSecurityEvaluator securityEvaluator;

    private Clock fixedClock;
    private ScheduledReportExecutionService executionService;

    private static final String TENANT_ID = "tenant-scheduled-1";
    // Fixed time: 2026-11-27 10:00:00 IST (UTC: 2026-11-27 04:30:00Z)
    private static final Instant NOW = Instant.parse("2026-11-27T04:30:00Z");
    private static final ZoneId ASIA_KOLKATA = ZoneId.of("Asia/Kolkata");

    @BeforeEach
    void setUp() {
        fixedClock = Clock.fixed(NOW, ASIA_KOLKATA);
        executionService = new ScheduledReportExecutionService(
                scheduledReportRepository,
                reportExportService,
                emailService,
                lockManager,
                userRepository,
                securityEvaluator,
                fixedClock
        );
    }

    // =========================================================================
    // 1. SCHEDULE CALCULATOR TESTS (Asia/Kolkata Semantics)
    // =========================================================================

    @Test
    @DisplayName("NextRun: Daily schedule configured for 09:00 IST advances to tomorrow when run at 10:00 IST")
    void testComputeNextRun_Daily_AdvancesToTomorrow() {
        // Run time: 10:00 IST -> configured delivery time 09:00 IST has passed today -> next run is tomorrow at 09:00 IST
        Instant nextRun = ScheduledReportScheduleCalculator.computeNextRun("DAILY", "09:00", NOW);
        ZonedDateTime nextRunZdt = nextRun.atZone(ASIA_KOLKATA);

        assertThat(nextRunZdt.getYear()).isEqualTo(2026);
        assertThat(nextRunZdt.getMonthValue()).isEqualTo(11);
        assertThat(nextRunZdt.getDayOfMonth()).isEqualTo(28);
        assertThat(nextRunZdt.getHour()).isEqualTo(9);
        assertThat(nextRunZdt.getMinute()).isEqualTo(0);
    }

    @Test
    @DisplayName("NextRun: Daily schedule configured for 18:30 IST schedules for today when run at 10:00 IST")
    void testComputeNextRun_Daily_SchedulesForToday() {
        // Run time: 10:00 IST -> configured 18:30 IST is in the future today
        Instant nextRun = ScheduledReportScheduleCalculator.computeNextRun("DAILY", "18:30", NOW);
        ZonedDateTime nextRunZdt = nextRun.atZone(ASIA_KOLKATA);

        assertThat(nextRunZdt.getDayOfMonth()).isEqualTo(27);
        assertThat(nextRunZdt.getHour()).isEqualTo(18);
        assertThat(nextRunZdt.getMinute()).isEqualTo(30);
    }

    @Test
    @DisplayName("NextRun: Weekly schedule advances to next Monday at configured IST time")
    void testComputeNextRun_Weekly_NextMonday() {
        // 2026-11-27 is a Friday. Next Monday is 2026-11-30.
        Instant nextRun = ScheduledReportScheduleCalculator.computeNextRun("WEEKLY", "09:00", NOW);
        ZonedDateTime nextRunZdt = nextRun.atZone(ASIA_KOLKATA);

        assertThat(nextRunZdt.getDayOfMonth()).isEqualTo(30);
        assertThat(nextRunZdt.getHour()).isEqualTo(9);
        assertThat(nextRunZdt.getMinute()).isEqualTo(0);
    }

    @Test
    @DisplayName("NextRun: Monthly schedule advances to 1st of next month at configured IST time")
    void testComputeNextRun_Monthly_FirstOfNextMonth() {
        // Run time in November 2026 -> next run is December 1, 2026 at 09:00 IST
        Instant nextRun = ScheduledReportScheduleCalculator.computeNextRun("MONTHLY", "09:00", NOW);
        ZonedDateTime nextRunZdt = nextRun.atZone(ASIA_KOLKATA);

        assertThat(nextRunZdt.getYear()).isEqualTo(2026);
        assertThat(nextRunZdt.getMonthValue()).isEqualTo(12);
        assertThat(nextRunZdt.getDayOfMonth()).isEqualTo(1);
        assertThat(nextRunZdt.getHour()).isEqualTo(9);
    }

    @Test
    @DisplayName("ReportingPeriod: Daily report computes strictly previous completed calendar day [yesterday 00:00 to today 00:00 IST)")
    void testReportingPeriod_Daily_PreviousCompletedDay() {
        var period = ScheduledReportScheduleCalculator.computeReportingPeriod("DAILY", NOW);
        ZonedDateTime startZdt = period.start().atZone(ASIA_KOLKATA);
        ZonedDateTime endZdt = period.end().atZone(ASIA_KOLKATA);

        // November 27 -> Yesterday was November 26
        assertThat(startZdt.getDayOfMonth()).isEqualTo(26);
        assertThat(startZdt.getHour()).isEqualTo(0);
        assertThat(endZdt.getDayOfMonth()).isEqualTo(27);
        assertThat(endZdt.getHour()).isEqualTo(0);
        assertThat(period.label()).contains("2026-11-26");
    }

    @Test
    @DisplayName("ReportingPeriod: Monthly report computes strictly previous completed calendar month")
    void testReportingPeriod_Monthly_PreviousCompletedMonth() {
        var period = ScheduledReportScheduleCalculator.computeReportingPeriod("MONTHLY", NOW);
        ZonedDateTime startZdt = period.start().atZone(ASIA_KOLKATA);
        ZonedDateTime endZdt = period.end().atZone(ASIA_KOLKATA);

        // November -> Previous completed month is October
        assertThat(startZdt.getMonthValue()).isEqualTo(10);
        assertThat(startZdt.getDayOfMonth()).isEqualTo(1);
        assertThat(endZdt.getMonthValue()).isEqualTo(11);
        assertThat(endZdt.getDayOfMonth()).isEqualTo(1);
        assertThat(period.label()).contains("2026-10");
    }

    // =========================================================================
    // 2. EXECUTION ENGINE TESTS
    // =========================================================================

    @Test
    @DisplayName("Execution: Successful execution generates PDF, sends email, and advances next_run_at")
    void testProcessSingleSchedule_Success() {
        ScheduledReport schedule = ScheduledReport.builder()
                .id(101L)
                .tenantId(TENANT_ID)
                .reportName("Daily Sales Overview")
                .frequency("DAILY")
                .deliveryTimeIst("09:00")
                .recipientEmail("owner@store.com")
                .exportFormat("PDF")
                .isActive(true)
                .createdBy("shop_owner")
                .nextRunAt(NOW)
                .build();

        var lockHandle = mock(ScheduledReportLockManager.LockHandle.class);
        when(lockHandle.isAcquired()).thenReturn(true);
        when(lockManager.tryAcquireLock(101L)).thenReturn(lockHandle);

        byte[] fakePdf = "%PDF-1.4 test report payload".getBytes();
        when(reportExportService.exportSalesPdf(eq(TENANT_ID), any(), any(), any())).thenReturn(fakePdf);

        ScheduledReportExecutionResultDto result = executionService.processSingleSchedule(schedule, NOW, null);

        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo("SUCCESS");
        assertThat(result.getRecipientEmail()).isEqualTo("owner@store.com");

        // Verify email was sent with attachment
        verify(emailService, times(1)).sendReportEmailWithAttachment(
                eq("owner@store.com"),
                contains("Daily Sales Overview"),
                anyString(),
                startsWith("report_sales_"),
                eq("application/pdf"),
                eq(fakePdf)
        );

        // Verify schedule updated
        assertThat(schedule.getLastStatus()).isEqualTo("SUCCESS");
        assertThat(schedule.getLastRunAt()).isEqualTo(NOW);
        assertThat(schedule.getLastError()).isNull();
        assertThat(schedule.getNextRunAt()).isAfter(NOW);
        verify(scheduledReportRepository, times(1)).save(schedule);
    }

    @Test
    @DisplayName("Concurrency: If another instance holds the lock, execution is SKIPPED without email dispatch")
    void testProcessSingleSchedule_ConcurrentLock_Skipped() {
        ScheduledReport schedule = ScheduledReport.builder()
                .id(102L)
                .tenantId(TENANT_ID)
                .reportName("Inventory Valuation")
                .frequency("DAILY")
                .deliveryTimeIst("09:00")
                .recipientEmail("owner@store.com")
                .exportFormat("EXCEL")
                .build();

        var lockHandle = mock(ScheduledReportLockManager.LockHandle.class);
        when(lockHandle.isAcquired()).thenReturn(false);
        when(lockManager.tryAcquireLock(102L)).thenReturn(lockHandle);

        ScheduledReportExecutionResultDto result = executionService.processSingleSchedule(schedule, NOW, null);

        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo("SKIPPED");
        assertThat(result.getMessage()).contains("Concurrent execution");

        verifyNoInteractions(reportExportService);
        verifyNoInteractions(emailService);
        verify(scheduledReportRepository, never()).save(any());
    }

    @Test
    @DisplayName("Failure Handling: Empty generated payload marks status FAILED and does not crash")
    void testProcessSingleSchedule_EmptyPayload_MarksFailed() {
        ScheduledReport schedule = ScheduledReport.builder()
                .id(103L)
                .tenantId(TENANT_ID)
                .reportName("Sales Overview")
                .frequency("DAILY")
                .deliveryTimeIst("09:00")
                .recipientEmail("owner@store.com")
                .exportFormat("PDF")
                .createdBy("shop_owner")
                .build();

        var lockHandle = mock(ScheduledReportLockManager.LockHandle.class);
        when(lockHandle.isAcquired()).thenReturn(true);
        when(lockManager.tryAcquireLock(103L)).thenReturn(lockHandle);

        when(reportExportService.exportSalesPdf(eq(TENANT_ID), any(), any(), any())).thenReturn(new byte[0]);

        ScheduledReportExecutionResultDto result = executionService.processSingleSchedule(schedule, NOW, null);

        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo("FAILED");
        assertThat(result.getMessage()).contains("empty");

        verifyNoInteractions(emailService);
        assertThat(schedule.getLastStatus()).isEqualTo("FAILED");
        assertThat(schedule.getLastError()).contains("empty");
        verify(scheduledReportRepository, times(1)).save(schedule);
    }

    @Test
    @DisplayName("Failure Handling: Email transport error records sanitized FAILED status and advances next_run_at")
    void testProcessSingleSchedule_EmailFailure_RecordsError() {
        ScheduledReport schedule = ScheduledReport.builder()
                .id(104L)
                .tenantId(TENANT_ID)
                .reportName("Product Performance")
                .frequency("DAILY")
                .deliveryTimeIst("09:00")
                .recipientEmail("owner@store.com")
                .exportFormat("EXCEL")
                .createdBy("shop_owner")
                .build();

        var lockHandle = mock(ScheduledReportLockManager.LockHandle.class);
        when(lockHandle.isAcquired()).thenReturn(true);
        when(lockManager.tryAcquireLock(104L)).thenReturn(lockHandle);

        byte[] fakeXlsx = "PK fake xlsx content".getBytes();
        when(reportExportService.exportProductsExcel(eq(TENANT_ID), any(), any(), any())).thenReturn(fakeXlsx);

        doThrow(new RuntimeException("SMTP connection timeout password=supersecret"))
                .when(emailService).sendReportEmailWithAttachment(any(), any(), any(), any(), any(), any());

        ScheduledReportExecutionResultDto result = executionService.processSingleSchedule(schedule, NOW, null);

        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo("FAILED");

        assertThat(schedule.getLastStatus()).isEqualTo("FAILED");
        // Sensitive password should be masked
        assertThat(schedule.getLastError()).doesNotContain("supersecret");
        assertThat(schedule.getLastError()).contains("***");
        // Schedule next run is advanced to prevent tight-loop retries
        assertThat(schedule.getNextRunAt()).isAfter(NOW);
        verify(scheduledReportRepository, times(1)).save(schedule);
    }

    @Test
    @DisplayName("Security: Staff without permission attempting restricted Udhari export is rejected at execution time")
    void testProcessSingleSchedule_RestrictedReport_AccessDenied() {
        ScheduledReport schedule = ScheduledReport.builder()
                .id(105L)
                .tenantId(TENANT_ID)
                .reportName("Customer Udhari Aging")
                .frequency("WEEKLY")
                .deliveryTimeIst("09:00")
                .recipientEmail("staff@store.com")
                .exportFormat("PDF")
                .createdBy("staff_user")
                .build();

        var lockHandle = mock(ScheduledReportLockManager.LockHandle.class);
        when(lockHandle.isAcquired()).thenReturn(true);
        when(lockManager.tryAcquireLock(105L)).thenReturn(lockHandle);

        doThrow(new AccessDeniedException("Staff is not authorized to access restricted owner-level reports: UDHARI"))
                .when(securityEvaluator).validateExportAccess(eq(TENANT_ID), any(), eq("UDHARI"));

        ScheduledReportExecutionResultDto result = executionService.processSingleSchedule(schedule, NOW, null);

        assertThat(result.getStatus()).isEqualTo("FAILED");
        assertThat(result.getMessage()).contains("Staff is not authorized");
        assertThat(schedule.getLastStatus()).isEqualTo("FAILED");
        verifyNoInteractions(reportExportService);
        verifyNoInteractions(emailService);
    }

    @Test
    @DisplayName("PURCHASES Supported: Schedules referencing PURCHASES execute via exportCategoryExcel (V30 Purchase Module)")
    void testProcessSingleSchedule_PurchasesCategory_Supported() {
        ScheduledReport schedule = ScheduledReport.builder()
                .id(106L)
                .tenantId(TENANT_ID)
                .reportName("Monthly Purchases Register")
                .frequency("MONTHLY")
                .deliveryTimeIst("09:00")
                .recipientEmail("owner@store.com")
                .exportFormat("EXCEL")
                .createdBy("shop_owner")
                .build();

        var lockHandle = mock(ScheduledReportLockManager.LockHandle.class);
        when(lockHandle.isAcquired()).thenReturn(true);
        when(lockManager.tryAcquireLock(106L)).thenReturn(lockHandle);
        when(reportExportService.exportCategoryExcel(eq(TENANT_ID), eq("PURCHASES"), any()))
                .thenReturn("excel-bytes".getBytes());

        ScheduledReportExecutionResultDto result = executionService.processSingleSchedule(schedule, NOW, null);

        assertThat(result.getStatus()).isEqualTo("SUCCESS");
        assertThat(schedule.getLastStatus()).isEqualTo("SUCCESS");
        verify(reportExportService).exportCategoryExcel(eq(TENANT_ID), eq("PURCHASES"), any());
        verify(emailService, times(1)).sendReportEmailWithAttachment(eq("owner@store.com"), anyString(), anyString(), anyString(), anyString(), any());
    }

    @Test
    @DisplayName("Crash Recovery Scenario B: Crash during report generation releases lock and allows restart pickup")
    void testProcessSingleSchedule_CrashBeforeEmailDispatch_LockReleased() {
        ScheduledReport schedule = ScheduledReport.builder()
                .id(107L)
                .tenantId(TENANT_ID)
                .reportName("Daily Sales Export")
                .frequency("DAILY")
                .deliveryTimeIst("09:00")
                .recipientEmail("owner@store.com")
                .exportFormat("PDF")
                .createdBy("shop_owner")
                .nextRunAt(NOW)
                .build();

        var lockHandle = mock(ScheduledReportLockManager.LockHandle.class);
        when(lockHandle.isAcquired()).thenReturn(true);
        when(lockManager.tryAcquireLock(107L)).thenReturn(lockHandle);

        when(reportExportService.exportSalesPdf(any(), any(), any(), any()))
                .thenThrow(new OutOfMemoryError("Simulated OOM crash during report generation"));

        // When a hard crash occurs during generation
        org.junit.jupiter.api.Assertions.assertThrows(OutOfMemoryError.class, () ->
                executionService.processSingleSchedule(schedule, NOW, null)
        );

        // Crucial crash recovery guarantee: try-with-resources lock.close() is ALWAYS invoked
        verify(lockHandle, times(1)).close();
        // Zero emails were dispatched
        verifyNoInteractions(emailService);
        // nextRunAt was NOT advanced because status save never occurred
        assertThat(schedule.getNextRunAt()).isEqualTo(NOW);
    }

    @Test
    @DisplayName("Crash Recovery Scenario C: Email accepted by SMTP, but app crashes before DB status persistence -> Best-effort with possible duplicate delivery")
    void testProcessSingleSchedule_EmailAcceptedCrashBeforePersistence_DemonstratesPossibleDuplicateDelivery() {
        ScheduledReport schedule = ScheduledReport.builder()
                .id(108L)
                .tenantId(TENANT_ID)
                .reportName("Daily Sales Overview")
                .frequency("DAILY")
                .deliveryTimeIst("09:00")
                .recipientEmail("owner@store.com")
                .exportFormat("PDF")
                .createdBy("shop_owner")
                .nextRunAt(NOW)
                .build();

        var lockHandle = mock(ScheduledReportLockManager.LockHandle.class);
        when(lockHandle.isAcquired()).thenReturn(true);
        when(lockManager.tryAcquireLock(108L)).thenReturn(lockHandle);

        byte[] fakePdf = "%PDF-1.4 test report payload".getBytes();
        when(reportExportService.exportSalesPdf(eq(TENANT_ID), any(), any(), any())).thenReturn(fakePdf);

        // SMTP accepts email cleanly
        doNothing().when(emailService).sendReportEmailWithAttachment(any(), any(), any(), any(), any(), any());

        // Simulate crash/DB failure during status persistence
        when(scheduledReportRepository.save(any()))
                .thenThrow(new RuntimeException("PostgreSQL Connection Terminated Abruptly (Crash)"));

        // Expect exception to escape when DB persistence crashes completely
        org.junit.jupiter.api.Assertions.assertThrows(RuntimeException.class, () ->
                executionService.processSingleSchedule(schedule, NOW, null)
        );

        // Caught in finally block, lock is released cleanly
        verify(lockHandle, times(1)).close();

        // Email WAS sent to SMTP recipient
        verify(emailService, times(1)).sendReportEmailWithAttachment(
                eq("owner@store.com"), anyString(), anyString(), anyString(), anyString(), eq(fakePdf)
        );

        // This documents that SMTP lack of 2PC means the email reached recipient,
        // but DB could not record SUCCESS. Upon restart, next_run_at remains due,
        // resulting in possible duplicate delivery. Because known failures in Scenario D
        // advance next_run_at without retrying that occurrence, the overall guarantee
        // is Best-Effort Delivery with Possible Duplicate Delivery, NOT guaranteed At-Least-Once.
    }
}
