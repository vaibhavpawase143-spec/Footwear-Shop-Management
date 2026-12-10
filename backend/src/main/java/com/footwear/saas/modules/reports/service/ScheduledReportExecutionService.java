package com.footwear.saas.modules.reports.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.auth.service.EmailService;
import com.footwear.saas.modules.reports.dto.CustomReportQueryDto;
import com.footwear.saas.modules.reports.dto.CustomReportResultDto;
import com.footwear.saas.modules.reports.dto.ScheduledReportExecutionResultDto;
import com.footwear.saas.modules.reports.entity.ScheduledReport;
import com.footwear.saas.modules.reports.export.ReportExportService;
import com.footwear.saas.modules.reports.export.ReportSecurityEvaluator;
import com.footwear.saas.modules.reports.repository.ScheduledReportRepository;
import com.footwear.saas.multitenancy.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Set;

@Service
public class ScheduledReportExecutionService {

    private static final Logger log = LoggerFactory.getLogger(ScheduledReportExecutionService.class);

    private static final String EXCEL_CONTENT_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    private static final String PDF_CONTENT_TYPE = "application/pdf";
    private static final DateTimeFormatter DATE_SUFFIX_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd")
            .withZone(ScheduledReportScheduleCalculator.ASIA_KOLKATA);

    private static final Set<String> ALLOWED_CATEGORIES = Set.of(
            "SALES", "PRODUCTS", "INVENTORY", "REGISTER_EOD", "CUSTOMERS",
            "UDHARI", "GST", "RETURNS", "PAYMENTS", "FAST_SLOW", "LOW_STOCK",
            "BRANDS_CATEGORIES", "HOURLY_RUSH", "SALESPERSON_PERFORMANCE", "LOCATION_CONSOLIDATION",
            "PURCHASES", "CUSTOM"
    );

    private static final Set<String> ALLOWED_FORMATS = Set.of("PDF", "EXCEL", "XLSX");

    private final ScheduledReportRepository scheduledReportRepository;
    private final ReportExportService reportExportService;
    private final EmailService emailService;
    private final ScheduledReportLockManager lockManager;
    private final UserRepository userRepository;
    private final ReportSecurityEvaluator securityEvaluator;
    private final Clock clock;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private CustomReportBuilderService customReportBuilderService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private ObjectMapper objectMapper;

    public ScheduledReportExecutionService(
            ScheduledReportRepository scheduledReportRepository,
            ReportExportService reportExportService,
            EmailService emailService,
            ScheduledReportLockManager lockManager,
            UserRepository userRepository,
            ReportSecurityEvaluator securityEvaluator,
            Clock clock
    ) {
        this.scheduledReportRepository = scheduledReportRepository;
        this.reportExportService = reportExportService;
        this.emailService = emailService;
        this.lockManager = lockManager;
        this.userRepository = userRepository;
        this.securityEvaluator = securityEvaluator;
        this.clock = clock;
    }

    @Scheduled(cron = "${app.reports.scheduler.cron:0 */5 * * * *}")
    public void runScheduledReportWorker() {
        Instant now = clock.instant();
        List<ScheduledReport> dueReports = scheduledReportRepository.findByIsActiveTrueAndNextRunAtLessThanEqual(now);
        if (dueReports.isEmpty()) {
            return;
        }

        log.info("[SCHEDULED-REPORT-WORKER] Found {} due reports for execution at {}", dueReports.size(), now);
        for (ScheduledReport schedule : dueReports) {
            try {
                processSingleSchedule(schedule, now, null);
            } catch (Exception e) {
                log.error("[SCHEDULED-REPORT-WORKER] Unexpected error processing schedule ID {}: {}",
                        schedule.getId(), sanitizeErrorMessage(e.getMessage()));
            }
        }
    }

    @Transactional
    public ScheduledReportExecutionResultDto executeScheduleNow(Long scheduleId, UserPrincipal principal) {
        if (scheduleId == null) {
            throw new IllegalArgumentException("Schedule ID is required");
        }
        String tenantId = principal.getTenantId();
        ScheduledReport schedule = scheduledReportRepository.findByIdAndTenantId(scheduleId, tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Scheduled report not found for ID: " + scheduleId));

        return processSingleSchedule(schedule, clock.instant(), principal);
    }

    public ScheduledReportExecutionResultDto processSingleSchedule(
            ScheduledReport schedule,
            Instant executionTime,
            UserPrincipal explicitPrincipal
    ) {
        Long scheduleId = schedule.getId();
        String tenantId = schedule.getTenantId();

        try (ScheduledReportLockManager.LockHandle lock = lockManager.tryAcquireLock(scheduleId)) {
            if (!lock.isAcquired()) {
                log.info("[SCHEDULED-REPORT-ENGINE] Schedule {} is currently being processed by another worker; skipping.", scheduleId);
                return ScheduledReportExecutionResultDto.builder()
                        .scheduleId(scheduleId)
                        .reportName(schedule.getReportName())
                        .status("SKIPPED")
                        .message("Concurrent execution in progress")
                        .executedAt(executionTime)
                        .build();
            }

            TenantContext.setTenantId(tenantId);
            try {
                // 1. Validate recipient email
                String recipient = schedule.getRecipientEmail();
                if (recipient == null || !recipient.contains("@")) {
                    throw new IllegalArgumentException("Invalid recipient email address: " + recipient);
                }

                // 2. Validate format
                String format = schedule.getExportFormat() != null ? schedule.getExportFormat().toUpperCase().trim() : "PDF";
                if (!ALLOWED_FORMATS.contains(format)) {
                    throw new IllegalArgumentException("Unsupported export format: " + format + ". Allowed: " + ALLOWED_FORMATS);
                }

                // 3. Resolve and validate report category
                String category = resolveCategory(schedule);
                if (!ALLOWED_CATEGORIES.contains(category)) {
                    throw new IllegalArgumentException("Unsupported report category: " + category + ". Allowed: " + ALLOWED_CATEGORIES);
                }

                // 4. Resolve UserPrincipal for export generation and authorization check
                UserPrincipal principal = explicitPrincipal;
                if (principal == null) {
                    principal = resolveCreatorPrincipal(schedule);
                }

                // 5. Strict security authorization check at execution time
                securityEvaluator.validateExportAccess(tenantId, principal, category);

                // 6. Compute predictable completed reporting period
                ScheduledReportScheduleCalculator.ReportPeriod period =
                        ScheduledReportScheduleCalculator.computeReportingPeriod(schedule.getFrequency(), executionTime);

                // 7. Generate export bytes
                byte[] reportBytes = generateReportBytes(tenantId, schedule, category, format, period, principal);
                if (reportBytes == null || reportBytes.length == 0) {
                    throw new IllegalStateException("Generated report payload is empty");
                }

                // 8. Prepare email attachment metadata
                boolean isExcel = "EXCEL".equals(format) || "XLSX".equals(format);
                String ext = isExcel ? "xlsx" : "pdf";
                String contentType = isExcel ? EXCEL_CONTENT_TYPE : PDF_CONTENT_TYPE;
                String dateStr = DATE_SUFFIX_FORMAT.format(executionTime);
                String filename = "report_" + category.toLowerCase() + "_" + dateStr + "." + ext;

                String subject = "[Footwear SaaS] " + schedule.getReportName() + " (" + period.label() + ")";
                String body = buildEmailBody(schedule, period, category, format);

                // 9. Send email with attachment
                emailService.sendReportEmailWithAttachment(recipient, subject, body, filename, contentType, reportBytes);

                // 10. Compute next run in Asia/Kolkata timezone
                Instant nextRun = ScheduledReportScheduleCalculator.computeNextRun(
                        schedule.getFrequency(),
                        schedule.getDeliveryTimeIst(),
                        executionTime
                );

                // 11. Update schedule status to SUCCESS
                schedule.setLastStatus("SUCCESS");
                schedule.setLastRunAt(executionTime);
                schedule.setNextRunAt(nextRun);
                schedule.setLastError(null);
                scheduledReportRepository.save(schedule);

                log.info("[SCHEDULED-REPORT-ENGINE] Schedule {} ('{}') successfully delivered to {} for period {}",
                        scheduleId, schedule.getReportName(), recipient, period.label());

                return ScheduledReportExecutionResultDto.builder()
                        .scheduleId(scheduleId)
                        .reportName(schedule.getReportName())
                        .status("SUCCESS")
                        .recipientEmail(recipient)
                        .message("Report successfully generated and delivered")
                        .executedAt(executionTime)
                        .build();

            } catch (Exception e) {
                String safeError = sanitizeErrorMessage(e.getMessage());
                log.error("[SCHEDULED-REPORT-ENGINE] Execution failed for schedule ID {} ('{}'): {}",
                        scheduleId, schedule.getReportName(), safeError);

                // Advance next_run_at to regular next cycle to prevent infinite tight-loop failure retries
                Instant nextRun = ScheduledReportScheduleCalculator.computeNextRun(
                        schedule.getFrequency(),
                        schedule.getDeliveryTimeIst(),
                        executionTime
                );

                schedule.setLastStatus("FAILED");
                schedule.setLastError(safeError);
                schedule.setNextRunAt(nextRun);
                scheduledReportRepository.save(schedule);

                return ScheduledReportExecutionResultDto.builder()
                        .scheduleId(scheduleId)
                        .reportName(schedule.getReportName())
                        .status("FAILED")
                        .recipientEmail(schedule.getRecipientEmail())
                        .message("Execution failed: " + safeError)
                        .executedAt(executionTime)
                        .build();

            } finally {
                TenantContext.clear();
            }
        }
    }

    private String resolveCategory(ScheduledReport schedule) {
        if (schedule.getReport() != null && schedule.getReport().getCategory() != null) {
            return schedule.getReport().getCategory().toUpperCase().trim();
        }
        String name = schedule.getReportName() != null ? schedule.getReportName().toUpperCase() : "SALES";
        if (name.contains("PURCHASE")) return "PURCHASES";
        if (name.contains("SALES")) return "SALES";
        if (name.contains("PRODUCT")) return "PRODUCTS";
        if (name.contains("INVENTORY")) return "INVENTORY";
        if (name.contains("REGISTER") || name.contains("EOD")) return "REGISTER_EOD";
        if (name.contains("UDHARI")) return "UDHARI";
        if (name.contains("GST")) return "GST";
        if (name.contains("CUSTOMER")) return "CUSTOMERS";
        if (name.contains("RETURN")) return "RETURNS";
        if (name.contains("PAYMENT")) return "PAYMENTS";
        if (name.contains("FAST") || name.contains("SLOW")) return "FAST_SLOW";
        if (name.contains("LOW") || name.contains("STOCK")) return "LOW_STOCK";
        if (name.contains("BRAND") || name.contains("CATEGOR")) return "BRANDS_CATEGORIES";
        if (name.contains("RUSH") || name.contains("HOURLY")) return "HOURLY_RUSH";
        if (name.contains("SALESPERSON") || name.contains("STAFF")) return "SALESPERSON_PERFORMANCE";
        if (name.contains("LOCATION") || name.contains("STORE") || name.contains("WAREHOUSE")) return "LOCATION_CONSOLIDATION";
        return "SALES";
    }

    private UserPrincipal resolveCreatorPrincipal(ScheduledReport schedule) {
        String createdBy = schedule.getCreatedBy();
        String tenantId = schedule.getTenantId();

        User user = userRepository.findByTenantIdAndUsername(tenantId, createdBy)
                .or(() -> userRepository.findByUsername(createdBy))
                .orElse(null);

        if (user != null && Boolean.TRUE.equals(user.getIsActive())) {
            return UserPrincipal.create(user);
        }

        // Defensive internal identity scoped strictly to schedule's tenant
        return new UserPrincipal(
                0L,
                tenantId,
                createdBy != null ? createdBy : "system_scheduler",
                "scheduler@footwear.saas",
                "",
                true,
                true,
                Set.of(new SimpleGrantedAuthority("ROLE_SHOP_OWNER"))
        );
    }

    private byte[] generateReportBytes(
            String tenantId,
            ScheduledReport schedule,
            String category,
            String format,
            ScheduledReportScheduleCalculator.ReportPeriod period,
            UserPrincipal principal
    ) {
        boolean isExcel = "EXCEL".equals(format) || "XLSX".equals(format);
        Instant start = period.start();
        Instant end = period.end();

        return switch (category) {
            case "SALES" -> isExcel
                    ? reportExportService.exportSalesExcel(tenantId, start, end, principal)
                    : reportExportService.exportSalesPdf(tenantId, start, end, principal);
            case "PRODUCTS" -> isExcel
                    ? reportExportService.exportProductsExcel(tenantId, start, end, principal)
                    : reportExportService.exportProductsPdf(tenantId, start, end, principal);
            case "INVENTORY" -> isExcel
                    ? reportExportService.exportInventoryExcel(tenantId, principal)
                    : reportExportService.exportInventoryPdf(tenantId, principal);
            case "REGISTER_EOD" -> isExcel
                    ? reportExportService.exportRegisterEodExcel(tenantId, start, end, principal)
                    : reportExportService.exportRegisterEodPdf(tenantId, start, end, principal);
            case "UDHARI" -> isExcel
                    ? reportExportService.exportUdhariExcel(tenantId, principal)
                    : reportExportService.exportUdhariPdf(tenantId, principal);
            case "GST" -> isExcel
                    ? reportExportService.exportGstExcel(tenantId, start, end, principal)
                    : reportExportService.exportGstPdf(tenantId, start, end, principal);
            case "CUSTOMERS" -> isExcel
                    ? reportExportService.exportCategoryExcel(tenantId, "CUSTOMERS", principal)
                    : reportExportService.exportCategoryPdf(tenantId, "CUSTOMERS", principal);
            case "SALESPERSON_PERFORMANCE" -> isExcel
                    ? reportExportService.exportStaffPerformanceExcel(tenantId, start, end, principal)
                    : reportExportService.exportStaffPerformancePdf(tenantId, start, end, principal);
            case "LOCATION_CONSOLIDATION" -> isExcel
                    ? reportExportService.exportLocationConsolidationExcel(tenantId, start, end, null, principal)
                    : reportExportService.exportLocationConsolidationPdf(tenantId, start, end, null, principal);
            case "CUSTOM" -> executeSavedCustomReport(tenantId, schedule, isExcel, principal);
            default -> isExcel
                    ? reportExportService.exportCategoryExcel(tenantId, category, principal)
                    : reportExportService.exportCategoryPdf(tenantId, category, principal);
        };
    }

    private byte[] executeSavedCustomReport(String tenantId, ScheduledReport schedule, boolean isExcel, UserPrincipal principal) {
        if (customReportBuilderService == null) {
            throw new IllegalStateException("CustomReportBuilderService is not configured");
        }
        if (schedule.getReport() == null || schedule.getReport().getQueryConfig() == null || schedule.getReport().getQueryConfig().isBlank()) {
            throw new IllegalArgumentException("Saved custom report template with queryConfig is required for CUSTOM scheduled report");
        }
        try {
            ObjectMapper mapper = objectMapper != null ? objectMapper : new ObjectMapper().findAndRegisterModules();
            CustomReportQueryDto query = mapper.readValue(schedule.getReport().getQueryConfig(), CustomReportQueryDto.class);
            if (query.getName() == null || query.getName().isBlank()) {
                query.setName(schedule.getReport().getName());
            }
            CustomReportResultDto result = customReportBuilderService.runCustomReportForExport(tenantId, query, principal);
            return isExcel
                    ? reportExportService.exportCustomReportExcel(tenantId, result, principal)
                    : reportExportService.exportCustomReportPdf(tenantId, result, principal);
        } catch (IllegalArgumentException | IllegalStateException | AccessDeniedException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("Failed to execute saved custom report template: " + e.getMessage(), e);
        }
    }

    private String buildEmailBody(
            ScheduledReport schedule,
            ScheduledReportScheduleCalculator.ReportPeriod period,
            String category,
            String format
    ) {
        return """
                Hello,
                
                Please find attached your automated scheduled report for %s.
                
                Report Details:
                • Name: %s
                • Category: %s
                • Completed Period: %s
                • Format: %s
                • Timezone: Asia/Kolkata (IST)
                
                ---
                नमस्कार,
                आपला स्वयंचलित शेड्युल केलेला अहवाल सोबत जोडलेला आहे.
                
                Thank you,
                Footwear SaaS Automated Reporting Engine
                """.formatted(
                schedule.getReportName(),
                schedule.getReportName(),
                category,
                period.label(),
                format
        );
    }

    private String sanitizeErrorMessage(String message) {
        if (message == null || message.isBlank()) {
            return "Internal execution failure";
        }
        // Mask passwords, tokens, connection strings
        return message.replaceAll("(?i)(password|token|secret|credential)=[^&\\s]+", "$1=***")
                .replaceAll("(?i)jdbc:[a-zA-Z0-9:/_?=&]+", "jdbc:***");
    }
}
