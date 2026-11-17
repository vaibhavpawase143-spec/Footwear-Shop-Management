package com.footwear.saas.modules.reports.service;

import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.pos.entity.Sale;
import com.footwear.saas.modules.pos.entity.SaleItem;
import com.footwear.saas.modules.pos.repository.SaleRepository;
import com.footwear.saas.modules.reports.dto.CustomReportQueryDto;
import com.footwear.saas.modules.reports.dto.CustomReportResultDto;
import com.footwear.saas.modules.reports.entity.StaffReportPermission;
import com.footwear.saas.modules.reports.repository.StaffReportPermissionRepository;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class CustomReportBuilderService {

    private static final Logger log = LoggerFactory.getLogger(CustomReportBuilderService.class);
    private static final ZoneId ASIA_KOLKATA = ZoneId.of("Asia/Kolkata");

    private final SaleRepository saleRepository;
    private final StaffReportPermissionRepository permissionRepository;
    private final Clock clock;

    public CustomReportBuilderService(
            SaleRepository saleRepository,
            StaffReportPermissionRepository permissionRepository,
            Clock clock
    ) {
        this.saleRepository = saleRepository;
        this.permissionRepository = permissionRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public CustomReportResultDto runCustomReport(String tenantId, CustomReportQueryDto query, UserPrincipal principal) {
        // Enforce staff permission
        if (principal != null && principal.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_STAFF"))) {
            StaffReportPermission perm = permissionRepository.findByTenantIdAndUserId(tenantId, principal.getId()).orElse(null);
            if (perm == null || !Boolean.TRUE.equals(perm.getCanCreateCustom())) {
                throw new org.springframework.security.access.AccessDeniedException("Staff does not have permission to build custom reports");
            }
        }

        List<Sale> sales = saleRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);
        String dimension = (query.getDimensions() != null && !query.getDimensions().isEmpty())
                ? query.getDimensions().get(0).toUpperCase()
                : "DATE";

        Map<String, BigDecimal> revenueMap = new LinkedHashMap<>();
        Map<String, Integer> countMap = new LinkedHashMap<>();

        for (Sale s : sales) {
            String key;
            if ("DATE".equalsIgnoreCase(dimension)) {
                key = s.getCreatedAt().toString().substring(0, 10);
            } else if ("PAYMENT_MODE".equalsIgnoreCase(dimension)) {
                key = s.getPayments() != null && !s.getPayments().isEmpty() ? s.getPayments().get(0).getPaymentMethod() : "CASH";
            } else {
                key = "All Data";
            }

            BigDecimal currentRev = revenueMap.getOrDefault(key, BigDecimal.ZERO);
            BigDecimal saleAmt = s.getGrandTotal() != null ? s.getGrandTotal() : BigDecimal.ZERO;
            revenueMap.put(key, currentRev.add(saleAmt));
            countMap.put(key, countMap.getOrDefault(key, 0) + 1);
        }

        List<String> headers = List.of(dimension, "Transactions Count", "Total Revenue (₹)");
        List<Map<String, Object>> rows = new ArrayList<>();
        List<String> chartLabels = new ArrayList<>();
        List<Map<String, Object>> chartSeries = new ArrayList<>();
        List<Object> seriesData = new ArrayList<>();

        for (String k : revenueMap.keySet()) {
            rows.add(Map.of(
                    dimension, k,
                    "Transactions Count", countMap.getOrDefault(k, 0),
                    "Total Revenue (₹)", "₹ " + revenueMap.get(k)
            ));
            chartLabels.add(k);
            seriesData.add(revenueMap.get(k));
        }

        chartSeries.add(Map.of("name", "Revenue", "data", seriesData));

        return CustomReportResultDto.builder()
                .name(query.getName() != null ? query.getName() : "Custom Report")
                .chartType(query.getChartType() != null ? query.getChartType() : "BAR")
                .headers(headers)
                .rows(rows)
                .chartLabels(chartLabels)
                .chartSeries(chartSeries)
                .generatedAt(DateTimeFormatter.ISO_INSTANT.format(clock.instant()))
                .build();
    }

    public byte[] exportReportToExcel(CustomReportResultDto result) {
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Report Data");

            // Header Style
            CellStyle headerStyle = workbook.createCellStyle();
            Font font = workbook.createFont();
            font.setBold(true);
            font.setColor(IndexedColors.WHITE.getIndex());
            headerStyle.setFont(font);
            headerStyle.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            // Create Headers
            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < result.getHeaders().size(); i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(result.getHeaders().get(i));
                cell.setCellStyle(headerStyle);
            }

            // Create Data Rows
            int rIdx = 1;
            for (Map<String, Object> r : result.getRows()) {
                Row row = sheet.createRow(rIdx++);
                for (int cIdx = 0; cIdx < result.getHeaders().size(); cIdx++) {
                    String h = result.getHeaders().get(cIdx);
                    Object val = r.get(h);
                    Cell cell = row.createCell(cIdx);
                    cell.setCellValue(val != null ? val.toString() : "");
                }
            }

            for (int i = 0; i < result.getHeaders().size(); i++) {
                sheet.autoSizeColumn(i);
            }

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            workbook.write(baos);
            return baos.toByteArray();
        } catch (Exception e) {
            log.error("Failed to generate report Excel", e);
            throw new RuntimeException("Could not export report to Excel", e);
        }
    }
}
