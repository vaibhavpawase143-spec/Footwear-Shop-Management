package com.footwear.saas.modules.reports.service;

import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.reports.dto.*;
import com.footwear.saas.modules.reports.entity.StaffReportPermission;
import com.footwear.saas.modules.reports.repository.CustomReportRepository;
import com.footwear.saas.modules.reports.repository.CustomReportRepository.AggregateRow;
import com.footwear.saas.modules.reports.repository.StaffReportPermissionRepository;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class CustomReportBuilderService {

    private static final Logger log = LoggerFactory.getLogger(CustomReportBuilderService.class);
    private static final ZoneId ASIA_KOLKATA = ZoneId.of("Asia/Kolkata");
    private static final Locale INDIA_LOCALE = new Locale("en", "IN");
    public static final int MAX_EXPORT_ROWS = 10_000;
    public static final int MAX_PAGE_SIZE = 200;

    private final CustomReportRepository customReportRepository;
    private final StaffReportPermissionRepository permissionRepository;
    private final Clock clock;

    public CustomReportBuilderService(
            CustomReportRepository customReportRepository,
            StaffReportPermissionRepository permissionRepository,
            Clock clock
    ) {
        this.customReportRepository = customReportRepository;
        this.permissionRepository = permissionRepository;
        this.clock = clock;
    }

    public void validateExportAccess(String tenantId, UserPrincipal principal) {
        if (principal != null && principal.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_STAFF"))) {
            StaffReportPermission perm = permissionRepository.findByTenantIdAndUserId(tenantId, principal.getId()).orElse(null);
            if (perm == null || !Boolean.TRUE.equals(perm.getCanExport())) {
                throw new AccessDeniedException("Staff does not have permission to export reports");
            }
        }
    }

    public void validateBuilderAccess(String tenantId, UserPrincipal principal) {
        if (principal != null && principal.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_STAFF"))) {
            StaffReportPermission perm = permissionRepository.findByTenantIdAndUserId(tenantId, principal.getId()).orElse(null);
            if (perm == null || !Boolean.TRUE.equals(perm.getCanCreateCustom())) {
                throw new AccessDeniedException("Staff does not have permission to build custom reports");
            }
        }
    }

    @Transactional(readOnly = true)
    public CustomReportResultDto runCustomReport(String tenantId, CustomReportQueryDto query, UserPrincipal principal) {
        validateBuilderAccess(tenantId, principal);
        return executeAndBuildResult(tenantId, query, false);
    }

    @Transactional(readOnly = true)
    public CustomReportResultDto runCustomReportForExport(String tenantId, CustomReportQueryDto query, UserPrincipal principal) {
        validateBuilderAccess(tenantId, principal);
        validateExportAccess(tenantId, principal);
        return executeAndBuildResult(tenantId, query, true);
    }

    private CustomReportResultDto executeAndBuildResult(String tenantId, CustomReportQueryDto query, boolean forExport) {
        if (query == null) {
            query = new CustomReportQueryDto();
        }

        // 1. Parse and validate dimensions
        List<CustomReportDimension> dimensions = parseAndValidateDimensions(query.getDimensions());

        // 2. Parse and validate date grouping interval
        DateGroupingInterval dateInterval = DateGroupingInterval.fromString(query.getDateGrouping());

        // 3. Compute half-open date boundaries [startDate, endDate) in Asia/Kolkata
        DateRangeBoundaries boundaries = computeDateBoundaries(query);

        // 4. Parse and validate metrics against dimension compatibility
        Set<CustomReportMetric> metrics = parseAndValidateMetrics(query.getMetrics(), dimensions);

        // 5. Execute database-level aggregation via CustomReportRepository
        // For export, cap database-side retrieval at MAX_EXPORT_ROWS + 1 (10,001) to detect overflow without unbounded JVM memory usage
        List<AggregateRow> aggregateRows = forExport
                ? customReportRepository.executeAggregation(
                        tenantId,
                        dimensions,
                        metrics,
                        dateInterval,
                        boundaries.startInstant(),
                        boundaries.endInstant(),
                        MAX_EXPORT_ROWS + 1
                )
                : customReportRepository.executeAggregation(
                        tenantId,
                        dimensions,
                        metrics,
                        dateInterval,
                        boundaries.startInstant(),
                        boundaries.endInstant()
                );

        int totalRows = aggregateRows.size();
        if (forExport && totalRows > MAX_EXPORT_ROWS) {
            throw new IllegalArgumentException(
                    "Export row limit exceeded: result exceeds maximum allowed limit of "
                            + MAX_EXPORT_ROWS + " rows for Custom Report. Please narrow the date filter."
            );
        }

        // 6. Compute exact distinct invoice count for non-additive dimensions (BRAND, CATEGORY, PAYMENT_MODE)
        Long distinctInvoiceCountOverride = null;
        boolean hasOverlappingGroups = dimensions.contains(CustomReportDimension.BRAND)
                || dimensions.contains(CustomReportDimension.CATEGORY)
                || dimensions.contains(CustomReportDimension.PAYMENT_MODE);
        if (hasOverlappingGroups && metrics.contains(CustomReportMetric.INVOICE_COUNT)) {
            distinctInvoiceCountOverride = customReportRepository.countDistinctInvoices(
                    tenantId,
                    dimensions,
                    boundaries.startInstant(),
                    boundaries.endInstant()
            );
        }

        // 7. Calculate summary totals across all rows
        Map<String, Object> summaryTotals = computeSummaryTotals(aggregateRows, metrics, distinctInvoiceCountOverride);

        // 8. Sort aggregated rows
        sortRows(aggregateRows, query.getSortBy(), query.getSortDirection(), dimensions, metrics);

        // 9. Paginate aggregated rows (export retrieves all rows up to MAX_EXPORT_ROWS; preview uses MAX_PAGE_SIZE)
        int page;
        int size;
        int totalPages;
        List<AggregateRow> selectedRows;
        if (forExport) {
            page = 0;
            size = totalRows;
            totalPages = 1;
            selectedRows = aggregateRows;
        } else {
            page = query.getPage() != null ? Math.max(0, query.getPage()) : 0;
            size = query.getSize() != null ? Math.min(MAX_PAGE_SIZE, Math.max(1, query.getSize())) : 50;
            totalPages = totalRows > 0 ? (int) Math.ceil((double) totalRows / size) : 1;
            int fromIdx = Math.min(page * size, totalRows);
            int toIdx = Math.min(fromIdx + size, totalRows);
            selectedRows = fromIdx < toIdx ? aggregateRows.subList(fromIdx, toIdx) : Collections.emptyList();
        }

        // 10. Format headers and rows
        List<String> headers = buildHeaders(dimensions, metrics);
        List<Map<String, Object>> resultRows = new ArrayList<>(selectedRows.size());
        List<String> chartLabels = new ArrayList<>();
        List<BigDecimal> primaryMetricValues = new ArrayList<>();

        CustomReportMetric primaryMetric = metrics.iterator().next();

        for (AggregateRow agg : selectedRows) {
            Map<String, Object> rowMap = new LinkedHashMap<>();

            // Dimension columns
            StringBuilder labelBuilder = new StringBuilder();
            for (CustomReportDimension d : dimensions) {
                String dimName = d.getDisplayName();
                String val = agg.getDimension(dimName);
                rowMap.put(dimName, val != null ? val : "-");
                if (!labelBuilder.isEmpty()) labelBuilder.append(" / ");
                labelBuilder.append(val);
            }
            chartLabels.add(labelBuilder.toString());

            // Metric columns
            for (CustomReportMetric m : metrics) {
                Object val = agg.getMetric(m);
                rowMap.put(m.getDisplayName(), formatMetricValue(m, val));
                if (m == primaryMetric) {
                    primaryMetricValues.add(val instanceof BigDecimal bd ? bd : BigDecimal.valueOf(((Number) val).doubleValue()));
                }
            }

            resultRows.add(rowMap);
        }

        // 11. Build chart series
        List<Map<String, Object>> chartSeries = new ArrayList<>();
        chartSeries.add(Map.of(
                "name", primaryMetric.getDisplayName(),
                "data", primaryMetricValues
        ));

        // 12. Metric descriptions
        Map<String, String> metricDescriptions = new LinkedHashMap<>();
        for (CustomReportMetric m : metrics) {
            metricDescriptions.put(m.getDisplayName(), m.getDescription());
        }

        return CustomReportResultDto.builder()
                .name(query.getName() != null && !query.getName().isBlank() ? query.getName() : "Custom Sales Report")
                .chartType(query.getChartType() != null ? query.getChartType() : "BAR")
                .dimensions(dimensions.stream().map(Enum::name).toList())
                .metrics(metrics.stream().map(Enum::name).toList())
                .dateGrouping(dateInterval.name())
                .startDate(boundaries.startDisplay())
                .endDate(boundaries.endDisplay())
                .headers(headers)
                .rows(resultRows)
                .chartLabels(chartLabels)
                .chartSeries(chartSeries)
                .summaryTotals(summaryTotals)
                .metricDescriptions(metricDescriptions)
                .totalRows(totalRows)
                .page(page)
                .size(size)
                .totalPages(totalPages)
                .generatedAt(DateTimeFormatter.ISO_INSTANT.format(clock.instant()))
                .build();
    }

    // =========================================================================
    // VALIDATION HELPERS
    // =========================================================================

    public List<CustomReportDimension> parseAndValidateDimensions(List<String> rawDims) {
        if (rawDims == null || rawDims.isEmpty()) {
            return List.of(CustomReportDimension.DATE);
        }

        List<CustomReportDimension> dimensions = new ArrayList<>();
        for (String raw : rawDims) {
            if (raw == null || raw.isBlank()) continue;
            CustomReportDimension d = CustomReportDimension.fromString(raw);
            if (!dimensions.contains(d)) {
                dimensions.add(d);
            }
        }

        if (dimensions.isEmpty()) {
            return List.of(CustomReportDimension.DATE);
        }

        if (dimensions.size() > 2) {
            throw new IllegalArgumentException("Maximum of 2 dimensions can be selected simultaneously. Selected: " + dimensions.size());
        }

        if (dimensions.size() == 2) {
            validateDimensionPair(dimensions.get(0), dimensions.get(1));
        }

        return dimensions;
    }

    private void validateDimensionPair(CustomReportDimension d1, CustomReportDimension d2) {
        Set<CustomReportDimension> pair = EnumSet.of(d1, d2);

        // Allowed 2-dimension combinations
        boolean valid =
                pair.equals(EnumSet.of(CustomReportDimension.DATE, CustomReportDimension.SALESPERSON)) ||
                pair.equals(EnumSet.of(CustomReportDimension.DATE, CustomReportDimension.BRAND)) ||
                pair.equals(EnumSet.of(CustomReportDimension.DATE, CustomReportDimension.CATEGORY)) ||
                pair.equals(EnumSet.of(CustomReportDimension.DATE, CustomReportDimension.PAYMENT_MODE)) ||
                pair.equals(EnumSet.of(CustomReportDimension.BRAND, CustomReportDimension.CATEGORY)) ||
                pair.equals(EnumSet.of(CustomReportDimension.SALESPERSON, CustomReportDimension.BRAND)) ||
                pair.equals(EnumSet.of(CustomReportDimension.SALESPERSON, CustomReportDimension.CATEGORY)) ||
                pair.equals(EnumSet.of(CustomReportDimension.DATE, CustomReportDimension.LOCATION)) ||
                pair.equals(EnumSet.of(CustomReportDimension.SALESPERSON, CustomReportDimension.LOCATION)) ||
                pair.equals(EnumSet.of(CustomReportDimension.BRAND, CustomReportDimension.LOCATION)) ||
                pair.equals(EnumSet.of(CustomReportDimension.CATEGORY, CustomReportDimension.LOCATION));

        if (!valid) {
            throw new IllegalArgumentException(
                    "Unsupported dimension combination: [" + d1 + ", " + d2 + "]. " +
                    "Tender payment modes cannot be partitioned across merchandise items, and unsupported cross-joins are rejected."
            );
        }
    }

    public Set<CustomReportMetric> parseAndValidateMetrics(List<String> rawMetrics, List<CustomReportDimension> dimensions) {
        boolean hasPaymentMode = dimensions.contains(CustomReportDimension.PAYMENT_MODE);
        boolean hasBrandOrCategory = dimensions.contains(CustomReportDimension.BRAND) || dimensions.contains(CustomReportDimension.CATEGORY);

        Set<CustomReportMetric> metrics = new LinkedHashSet<>();

        if (rawMetrics == null || rawMetrics.isEmpty()) {
            if (hasPaymentMode) {
                metrics.add(CustomReportMetric.COLLECTIONS);
                metrics.add(CustomReportMetric.INVOICE_COUNT);
            } else if (hasBrandOrCategory) {
                metrics.add(CustomReportMetric.UNITS_SOLD);
                metrics.add(CustomReportMetric.ITEM_NET_SALES);
                metrics.add(CustomReportMetric.INVOICE_COUNT);
            } else {
                metrics.add(CustomReportMetric.INVOICE_COUNT);
                metrics.add(CustomReportMetric.NET_BILLING);
                metrics.add(CustomReportMetric.UNITS_SOLD);
            }
            return metrics;
        }

        for (String raw : rawMetrics) {
            if (raw == null || raw.isBlank()) continue;
            CustomReportMetric m = CustomReportMetric.fromString(raw);
            metrics.add(m);
        }

        if (metrics.isEmpty()) {
            metrics.add(CustomReportMetric.INVOICE_COUNT);
        }

        // Validate compatibility
        for (CustomReportMetric m : metrics) {
            if (hasPaymentMode) {
                if (m != CustomReportMetric.COLLECTIONS && m != CustomReportMetric.INVOICE_COUNT) {
                    throw new IllegalArgumentException(
                            "Metric '" + m + "' is incompatible with PAYMENT_MODE dimension. " +
                            "Invoice billing, discounts, and units are not partitioned per tender method."
                    );
                }
            } else if (hasBrandOrCategory) {
                if (m == CustomReportMetric.TAX_AMOUNT
                        || m == CustomReportMetric.TAXABLE_VALUE
                        || m == CustomReportMetric.DUE_AMOUNT
                        || m == CustomReportMetric.COLLECTIONS
                        || m == CustomReportMetric.DISCOUNT_AMOUNT
                        || m == CustomReportMetric.NET_BILLING) {
                    throw new IllegalArgumentException(
                            "Metric '" + m + "' is incompatible with BRAND / CATEGORY dimensions. " +
                            "Invoice-level discounts, taxable value, output GST, credit due, and tenders cannot be allocated per brand/category without arbitrary allocation. Use ITEM_DISCOUNT_AMOUNT or ITEM_NET_SALES instead."
                    );
                }
            } else {
                if (m == CustomReportMetric.ITEM_DISCOUNT_AMOUNT || m == CustomReportMetric.ITEM_NET_SALES) {
                    throw new IllegalArgumentException(
                            "Metric '" + m + "' is only supported with BRAND or CATEGORY merchandise dimensions. " +
                            "Use DISCOUNT_AMOUNT or NET_BILLING for invoice-level dimensions."
                    );
                }
            }
        }

        return metrics;
    }

    public record DateRangeBoundaries(Instant startInstant, Instant endInstant, String startDisplay, String endDisplay) {}

    public DateRangeBoundaries computeDateBoundaries(CustomReportQueryDto query) {
        LocalDate start = query.getStartDate();
        LocalDate end = query.getEndDate();

        if (start != null && end != null) {
            if (start.isAfter(end)) {
                throw new IllegalArgumentException("Start date (" + start + ") must be before or equal to end date (" + end + ").");
            }
            Instant startInstant = start.atStartOfDay(ASIA_KOLKATA).toInstant();
            Instant endInstant = end.plusDays(1).atStartOfDay(ASIA_KOLKATA).toInstant(); // Exclusive next-day boundary
            return new DateRangeBoundaries(startInstant, endInstant, start.toString(), end.toString());
        }

        // Preset computation relative to current time in Asia/Kolkata
        ZonedDateTime nowZdt = clock.instant().atZone(ASIA_KOLKATA);
        LocalDate today = nowZdt.toLocalDate();

        String preset = query.getDateRange() != null ? query.getDateRange().toUpperCase().trim() : "LAST_30_DAYS";

        LocalDate calcStart;
        LocalDate calcEnd = today;

        switch (preset) {
            case "TODAY" -> calcStart = today;
            case "YESTERDAY" -> {
                calcStart = today.minusDays(1);
                calcEnd = today.minusDays(1);
            }
            case "LAST_7_DAYS" -> calcStart = today.minusDays(6);
            case "THIS_MONTH" -> calcStart = today.withDayOfMonth(1);
            case "PREVIOUS_MONTH" -> {
                LocalDate prevMonthDay = today.minusMonths(1);
                calcStart = prevMonthDay.withDayOfMonth(1);
                calcEnd = prevMonthDay.withDayOfMonth(prevMonthDay.lengthOfMonth());
            }
            case "LAST_30_DAYS" -> calcStart = today.minusDays(29);
            default -> calcStart = today.minusDays(29);
        }

        Instant startInstant = calcStart.atStartOfDay(ASIA_KOLKATA).toInstant();
        Instant endInstant = calcEnd.plusDays(1).atStartOfDay(ASIA_KOLKATA).toInstant();
        return new DateRangeBoundaries(startInstant, endInstant, calcStart.toString(), calcEnd.toString());
    }

    private Map<String, Object> computeSummaryTotals(
            List<AggregateRow> rows,
            Set<CustomReportMetric> metrics,
            Long distinctInvoiceCountOverride
    ) {
        Map<String, Object> totals = new LinkedHashMap<>();

        long totalInvoices = 0;
        long totalUnits = 0;
        BigDecimal totalGross = BigDecimal.ZERO;
        BigDecimal totalDiscount = BigDecimal.ZERO;
        BigDecimal totalNet = BigDecimal.ZERO;
        BigDecimal totalTaxable = BigDecimal.ZERO;
        BigDecimal totalTax = BigDecimal.ZERO;
        BigDecimal totalCollections = BigDecimal.ZERO;
        BigDecimal totalDue = BigDecimal.ZERO;
        BigDecimal totalItemDiscount = BigDecimal.ZERO;
        BigDecimal totalItemNetSales = BigDecimal.ZERO;

        for (AggregateRow r : rows) {
            for (CustomReportMetric m : metrics) {
                Object val = r.getMetric(m);
                if (val instanceof Number num) {
                    switch (m) {
                        case INVOICE_COUNT -> totalInvoices += num.longValue();
                        case UNITS_SOLD -> totalUnits += num.longValue();
                        case GROSS_BILLING -> totalGross = totalGross.add(toBigDecimal(num));
                        case DISCOUNT_AMOUNT -> totalDiscount = totalDiscount.add(toBigDecimal(num));
                        case NET_BILLING -> totalNet = totalNet.add(toBigDecimal(num));
                        case TAXABLE_VALUE -> totalTaxable = totalTaxable.add(toBigDecimal(num));
                        case TAX_AMOUNT -> totalTax = totalTax.add(toBigDecimal(num));
                        case COLLECTIONS -> totalCollections = totalCollections.add(toBigDecimal(num));
                        case DUE_AMOUNT -> totalDue = totalDue.add(toBigDecimal(num));
                        case ITEM_DISCOUNT_AMOUNT -> totalItemDiscount = totalItemDiscount.add(toBigDecimal(num));
                        case ITEM_NET_SALES -> totalItemNetSales = totalItemNetSales.add(toBigDecimal(num));
                    }
                }
            }
        }

        long finalInvoiceTotal = distinctInvoiceCountOverride != null ? distinctInvoiceCountOverride : totalInvoices;

        for (CustomReportMetric m : metrics) {
            switch (m) {
                case INVOICE_COUNT -> totals.put(m.getDisplayName(), finalInvoiceTotal);
                case UNITS_SOLD -> totals.put(m.getDisplayName(), totalUnits);
                case GROSS_BILLING -> totals.put(m.getDisplayName(), formatInr(totalGross));
                case DISCOUNT_AMOUNT -> totals.put(m.getDisplayName(), formatInr(totalDiscount));
                case NET_BILLING -> totals.put(m.getDisplayName(), formatInr(totalNet));
                case TAXABLE_VALUE -> totals.put(m.getDisplayName(), formatInr(totalTaxable));
                case TAX_AMOUNT -> totals.put(m.getDisplayName(), formatInr(totalTax));
                case COLLECTIONS -> totals.put(m.getDisplayName(), formatInr(totalCollections));
                case DUE_AMOUNT -> totals.put(m.getDisplayName(), formatInr(totalDue));
                case ITEM_DISCOUNT_AMOUNT -> totals.put(m.getDisplayName(), formatInr(totalItemDiscount));
                case ITEM_NET_SALES -> totals.put(m.getDisplayName(), formatInr(totalItemNetSales));
            }
        }

        return totals;
    }

    private void sortRows(
            List<AggregateRow> rows,
            String sortBy,
            String sortDirection,
            List<CustomReportDimension> dimensions,
            Set<CustomReportMetric> metrics
    ) {
        if (sortBy == null || sortBy.isBlank()) return;

        boolean isDesc = "DESC".equalsIgnoreCase(sortDirection);

        // Check if sorting by dimension
        for (CustomReportDimension d : dimensions) {
            if (d.getDisplayName().equalsIgnoreCase(sortBy) || d.name().equalsIgnoreCase(sortBy)) {
                String dimName = d.getDisplayName();
                rows.sort((a, b) -> {
                    String v1 = a.getDimension(dimName);
                    String v2 = b.getDimension(dimName);
                    int cmp = v1.compareToIgnoreCase(v2);
                    return isDesc ? -cmp : cmp;
                });
                return;
            }
        }

        // Check if sorting by metric
        for (CustomReportMetric m : metrics) {
            if (m.getDisplayName().equalsIgnoreCase(sortBy) || m.name().equalsIgnoreCase(sortBy)) {
                rows.sort((a, b) -> {
                    Comparable val1 = (Comparable) a.getMetric(m);
                    Comparable val2 = (Comparable) b.getMetric(m);
                    if (val1 == null && val2 == null) return 0;
                    if (val1 == null) return isDesc ? 1 : -1;
                    if (val2 == null) return isDesc ? -1 : 1;
                    int cmp = val1.compareTo(val2);
                    return isDesc ? -cmp : cmp;
                });
                return;
            }
        }
    }

    private List<String> buildHeaders(List<CustomReportDimension> dimensions, Set<CustomReportMetric> metrics) {
        List<String> headers = new ArrayList<>();
        for (CustomReportDimension d : dimensions) {
            headers.add(d.getDisplayName());
        }
        for (CustomReportMetric m : metrics) {
            headers.add(m.getDisplayName());
        }
        return headers;
    }

    private Object formatMetricValue(CustomReportMetric metric, Object val) {
        if (val == null) return "-";
        if (metric == CustomReportMetric.INVOICE_COUNT || metric == CustomReportMetric.UNITS_SOLD) {
            return val;
        }
        if (val instanceof BigDecimal bd) {
            return formatInr(bd);
        }
        if (val instanceof Number num) {
            return formatInr(BigDecimal.valueOf(num.doubleValue()));
        }
        return val.toString();
    }

    private static String formatInr(BigDecimal amount) {
        if (amount == null) return "₹0.00";
        NumberFormat nf = NumberFormat.getCurrencyInstance(INDIA_LOCALE);
        return nf.format(amount).replace("INR", "₹").trim();
    }

    private static BigDecimal toBigDecimal(Number num) {
        if (num == null) return BigDecimal.ZERO;
        if (num instanceof BigDecimal bd) return bd;
        return BigDecimal.valueOf(num.doubleValue());
    }

    // =========================================================================
    // EXCEL EXPORT INTEGRATION
    // =========================================================================

    public byte[] exportReportToExcel(CustomReportResultDto result) {
        if (result.getRows().size() > MAX_EXPORT_ROWS) {
            throw new IllegalArgumentException("Export limit exceeded: cannot export more than " + MAX_EXPORT_ROWS + " rows.");
        }

        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Custom Report Data");

            // Header Style
            CellStyle headerStyle = workbook.createCellStyle();
            Font font = workbook.createFont();
            font.setBold(true);
            font.setColor(IndexedColors.WHITE.getIndex());
            headerStyle.setFont(font);
            headerStyle.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            headerStyle.setAlignment(HorizontalAlignment.CENTER);

            // Title Block
            CellStyle titleStyle = workbook.createCellStyle();
            Font titleFont = workbook.createFont();
            titleFont.setBold(true);
            titleFont.setFontHeightInPoints((short) 13);
            titleStyle.setFont(titleFont);

            Row titleRow = sheet.createRow(0);
            Cell titleCell = titleRow.createCell(0);
            titleCell.setCellValue(result.getName() != null ? result.getName() : "Custom Report");
            titleCell.setCellStyle(titleStyle);

            Row periodRow = sheet.createRow(1);
            periodRow.createCell(0).setCellValue("Period: " + result.getStartDate() + " to " + result.getEndDate() + " (Asia/Kolkata)");

            // Table Headers
            Row headerRow = sheet.createRow(3);
            for (int i = 0; i < result.getHeaders().size(); i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(result.getHeaders().get(i));
                cell.setCellStyle(headerStyle);
            }

            // Data Rows
            int rIdx = 4;
            for (Map<String, Object> r : result.getRows()) {
                Row row = sheet.createRow(rIdx++);
                for (int cIdx = 0; cIdx < result.getHeaders().size(); cIdx++) {
                    String h = result.getHeaders().get(cIdx);
                    Object val = r.get(h);
                    Cell cell = row.createCell(cIdx);
                    if (val instanceof Number num) {
                        cell.setCellValue(num.doubleValue());
                    } else {
                        cell.setCellValue(val != null ? val.toString() : "-");
                    }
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
            throw new RuntimeException("Could not export report to Excel: " + e.getMessage(), e);
        }
    }
}
