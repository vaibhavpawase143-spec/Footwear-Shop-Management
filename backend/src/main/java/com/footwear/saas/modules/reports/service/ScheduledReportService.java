package com.footwear.saas.modules.reports.service;

import com.footwear.saas.modules.reports.dto.SaveReportRequestDto;
import com.footwear.saas.modules.reports.dto.ScheduleReportRequestDto;
import com.footwear.saas.modules.reports.dto.StaffReportPermissionDto;
import com.footwear.saas.modules.reports.entity.SavedReport;
import com.footwear.saas.modules.reports.entity.ScheduledReport;
import com.footwear.saas.modules.reports.entity.StaffReportPermission;
import com.footwear.saas.modules.reports.repository.SavedReportRepository;
import com.footwear.saas.modules.reports.repository.ScheduledReportRepository;
import com.footwear.saas.modules.reports.repository.StaffReportPermissionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

@Service
public class ScheduledReportService {

    private static final Logger log = LoggerFactory.getLogger(ScheduledReportService.class);

    private final SavedReportRepository savedReportRepository;
    private final ScheduledReportRepository scheduledReportRepository;
    private final StaffReportPermissionRepository permissionRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.footwear.saas.modules.reports.cache.ReportCacheInvalidator reportCacheInvalidator;
    private final Clock clock;

    public ScheduledReportService(
            SavedReportRepository savedReportRepository,
            ScheduledReportRepository scheduledReportRepository,
            StaffReportPermissionRepository permissionRepository,
            Clock clock
    ) {
        this.savedReportRepository = savedReportRepository;
        this.scheduledReportRepository = scheduledReportRepository;
        this.permissionRepository = permissionRepository;
        this.clock = clock;
    }

    @Transactional
    public SavedReport saveReport(String tenantId, String username, SaveReportRequestDto dto) {
        SavedReport report = SavedReport.builder()
                .tenantId(tenantId)
                .name(dto.getName())
                .description(dto.getDescription())
                .category(dto.getCategory().toUpperCase())
                .queryConfig(dto.getQueryConfig())
                .chartType(dto.getChartType() != null ? dto.getChartType() : "TABLE")
                .isOwnerTemplate(Boolean.TRUE.equals(dto.getIsOwnerTemplate()))
                .isGlobalTemplate(Boolean.TRUE.equals(dto.getIsGlobalTemplate()))
                .createdBy(username)
                .build();
        return savedReportRepository.save(report);
    }

    @Transactional(readOnly = true)
    public List<SavedReport> getSavedReports(String tenantId) {
        return savedReportRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);
    }

    @Transactional
    public void deleteSavedReport(String tenantId, Long reportId) {
        savedReportRepository.findByIdAndTenantId(reportId, tenantId).ifPresent(savedReportRepository::delete);
    }

    @Transactional
    public ScheduledReport createSchedule(String tenantId, String username, ScheduleReportRequestDto dto) {
        SavedReport report = null;
        if (dto.getReportId() != null) {
            report = savedReportRepository.findByIdAndTenantId(dto.getReportId(), tenantId).orElse(null);
        }

        Instant nextRun = computeNextRun(dto.getFrequency(), dto.getDeliveryTimeIst(), clock.instant());

        ScheduledReport schedule = ScheduledReport.builder()
                .tenantId(tenantId)
                .report(report)
                .reportName(dto.getReportName())
                .frequency(dto.getFrequency().toUpperCase())
                .deliveryTimeIst(dto.getDeliveryTimeIst() != null ? dto.getDeliveryTimeIst() : "09:00")
                .recipientEmail(dto.getRecipientEmail())
                .exportFormat(dto.getExportFormat() != null ? dto.getExportFormat().toUpperCase() : "PDF")
                .isActive(Boolean.TRUE.equals(dto.getIsActive()))
                .nextRunAt(nextRun)
                .lastStatus("PENDING")
                .createdBy(username)
                .build();

        return scheduledReportRepository.save(schedule);
    }

    @Transactional(readOnly = true)
    public List<ScheduledReport> getScheduledReports(String tenantId) {
        return scheduledReportRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);
    }

    @Transactional
    public void deleteScheduledReport(String tenantId, Long scheduleId) {
        scheduledReportRepository.findByIdAndTenantId(scheduleId, tenantId).ifPresent(scheduledReportRepository::delete);
    }

    @Transactional(readOnly = true)
    public List<StaffReportPermissionDto> getStaffPermissions(String tenantId) {
        List<StaffReportPermission> perms = permissionRepository.findByTenantId(tenantId);
        List<StaffReportPermissionDto> dtos = new ArrayList<>();
        for (StaffReportPermission p : perms) {
            dtos.add(StaffReportPermissionDto.builder()
                    .userId(p.getUserId())
                    .canViewSales(Boolean.TRUE.equals(p.getCanViewSales()))
                    .canViewProfit(Boolean.TRUE.equals(p.getCanViewProfit()))
                    .canViewExpenses(Boolean.TRUE.equals(p.getCanViewExpenses()))
                    .canViewPurchases(Boolean.TRUE.equals(p.getCanViewPurchases()))
                    .canViewCollections(Boolean.TRUE.equals(p.getCanViewCollections()))
                    .canExport(Boolean.TRUE.equals(p.getCanExport()))
                    .canCreateCustom(Boolean.TRUE.equals(p.getCanCreateCustom()))
                    .build());
        }
        return dtos;
    }

    @Transactional
    public StaffReportPermission saveStaffPermission(String tenantId, StaffReportPermissionDto dto) {
        StaffReportPermission perm = permissionRepository.findByTenantIdAndUserId(tenantId, dto.getUserId())
                .orElseGet(() -> StaffReportPermission.builder()
                        .tenantId(tenantId)
                        .userId(dto.getUserId())
                        .build());

        perm.setCanViewSales(dto.isCanViewSales());
        perm.setCanViewProfit(dto.isCanViewProfit());
        perm.setCanViewExpenses(dto.isCanViewExpenses());
        perm.setCanViewPurchases(dto.isCanViewPurchases());
        perm.setCanViewCollections(dto.isCanViewCollections());
        perm.setCanExport(dto.isCanExport());
        perm.setCanCreateCustom(dto.isCanCreateCustom());
        StaffReportPermission saved = permissionRepository.save(perm);
        if (reportCacheInvalidator != null) {
            reportCacheInvalidator.invalidateAfterCommit(
                    tenantId,
                    com.footwear.saas.modules.reports.cache.CacheDomain.PERMISSIONS
            );
        }
        return saved;
    }

    private Instant computeNextRun(String frequency, String deliveryTimeIst, Instant from) {
        return ScheduledReportScheduleCalculator.computeNextRun(frequency, deliveryTimeIst, from);
    }
}
