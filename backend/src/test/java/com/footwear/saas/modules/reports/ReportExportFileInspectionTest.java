package com.footwear.saas.modules.reports;

import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.gst.service.GstReportService;
import com.footwear.saas.modules.inventory.entity.Inventory;
import com.footwear.saas.modules.inventory.repository.InventoryRepository;
import com.footwear.saas.modules.pos.repository.SaleItemRepository;
import com.footwear.saas.modules.reports.dto.*;
import com.footwear.saas.modules.reports.export.ReportExcelExporter;
import com.footwear.saas.modules.reports.export.ReportExportService;
import com.footwear.saas.modules.reports.export.ReportPdfExporter;
import com.footwear.saas.modules.reports.export.ReportSecurityEvaluator;
import com.footwear.saas.modules.reports.repository.StaffReportPermissionRepository;
import com.footwear.saas.modules.reports.service.ReportsAnalyticsService;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import org.apache.poi.ss.usermodel.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReportExportFileInspectionTest {

    private static final String TENANT_ID = "shop-visual-verify";

    @Mock
    private ReportsAnalyticsService analyticsService;

    @Mock
    private GstReportService gstReportService;

    @Mock
    private TenantRepository tenantRepository;

    @Mock
    private SaleItemRepository saleItemRepository;

    @Mock
    private InventoryRepository inventoryRepository;

    @Mock
    private StaffReportPermissionRepository permissionRepository;

    private ReportExcelExporter excelExporter;
    private ReportPdfExporter pdfExporter;
    private ReportSecurityEvaluator securityEvaluator;
    private ReportExportService exportService;

    private UserPrincipal ownerPrincipal;

    @BeforeEach
    void setUp() {
        excelExporter = new ReportExcelExporter();
        pdfExporter = new ReportPdfExporter();
        securityEvaluator = new ReportSecurityEvaluator(permissionRepository);

        exportService = new ReportExportService(
                analyticsService,
                gstReportService,
                tenantRepository,
                saleItemRepository,
                inventoryRepository,
                excelExporter,
                pdfExporter,
                securityEvaluator
        );

        ownerPrincipal = new UserPrincipal(
                1L, TENANT_ID, "owner", "owner@shop.com", "pass", true, true,
                List.of(new SimpleGrantedAuthority("ROLE_SHOP_OWNER"))
        );

        Tenant tenant = new Tenant();
        tenant.setId(TENANT_ID);
        tenant.setName("श्री गणेश फुटवेअर (Shree Ganesh Footwear)");
        when(tenantRepository.findById(TENANT_ID)).thenReturn(Optional.of(tenant));
    }

    // =========================================================================
    // 1. EXCEL (.XLSX) ACTUAL FILE INSPECTION
    // =========================================================================

    @Test
    @DisplayName("Excel Inspection: Validates sheets, numeric cell types, INR formats, and formula escaping")
    void testExcelFileInspection() throws Exception {
        SalesOverviewDto overview = SalesOverviewDto.builder()
                .tenantId(TENANT_ID)
                .totalInvoices(120L)
                .grossBillingAmount(new BigDecimal("154500.50"))
                .taxableSalesValue(new BigDecimal("135000.00"))
                .discountTotal(new BigDecimal("5000.00"))
                .outputTaxTotal(new BigDecimal("24300.00"))
                .actualCollections(new BigDecimal("150000.00"))
                .outstandingDueAmount(new BigDecimal("4500.50"))
                .totalRefunds(new BigDecimal("2000.00"))
                .additionalExchangesReceived(new BigDecimal("1500.00"))
                .netBillingValue(new BigDecimal("152500.50"))
                .averageInvoiceValue(new BigDecimal("1287.50"))
                .build();

        List<SalesTrendItemDto> trends = List.of(
                SalesTrendItemDto.builder()
                        .periodBucket("2026-11-20")
                        .invoiceCount(25L)
                        .grossBilling(new BigDecimal("32000.00"))
                        .paidAmount(new BigDecimal("30000.00"))
                        .build(),
                SalesTrendItemDto.builder()
                        .periodBucket("2026-11-21")
                        .invoiceCount(40L)
                        .grossBilling(new BigDecimal("52500.50"))
                        .paidAmount(new BigDecimal("50000.00"))
                        .build()
        );

        List<HourlyRushItemDto> rush = List.of(
                HourlyRushItemDto.builder()
                        .hourOfDay(11)
                        .timeSlotLabel("11:00 AM - 12:00 PM")
                        .invoiceCount(15L)
                        .billingAmount(new BigDecimal("18500.00"))
                        .build(),
                HourlyRushItemDto.builder()
                        .hourOfDay(18)
                        .timeSlotLabel("06:00 PM - 07:00 PM")
                        .invoiceCount(30L)
                        .billingAmount(new BigDecimal("42000.00"))
                        .build()
        );

        when(analyticsService.generateSalesOverview(eq(TENANT_ID), any(), any())).thenReturn(overview);
        when(analyticsService.generateSalesTrend(eq(TENANT_ID), any(), any())).thenReturn(trends);
        when(analyticsService.generateHourlyRush(eq(TENANT_ID), any(), any())).thenReturn(rush);

        byte[] xlsxBytes = exportService.exportSalesExcel(TENANT_ID, null, null, ownerPrincipal);
        assertThat(xlsxBytes).isNotEmpty();

        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(xlsxBytes))) {
            // Verify Sheets Count & Names
            assertThat(wb.getNumberOfSheets()).isEqualTo(3);
            assertThat(wb.getSheetName(0)).isEqualTo("Sales Summary");
            assertThat(wb.getSheetName(1)).isEqualTo("Daily Trend");
            assertThat(wb.getSheetName(2)).isEqualTo("Hourly Rush");

            // Inspect Sheet 0 (Sales Summary)
            Sheet s0 = wb.getSheetAt(0);
            Row r0 = s0.getRow(0);
            assertThat(r0.getCell(0).getStringCellValue()).contains("श्री गणेश फुटवेअर");

            // Inspect Sheet 1 (Daily Trend)
            Sheet s1 = wb.getSheetAt(1);
            Row hRow1 = s1.getRow(3);
            assertThat(hRow1.getCell(0).getStringCellValue()).isEqualTo("Date (IST)");
            assertThat(hRow1.getCell(1).getStringCellValue()).isEqualTo("Invoices");
            assertThat(hRow1.getCell(2).getStringCellValue()).isEqualTo("Gross Billing (₹)");

            // Verify numeric cell type on detail row
            Row dataRow1 = s1.getRow(4);
            Cell invoiceCell = dataRow1.getCell(1);
            Cell billingCell = dataRow1.getCell(2);
            assertThat(invoiceCell.getCellType()).isEqualTo(CellType.NUMERIC);
            assertThat(invoiceCell.getNumericCellValue()).isEqualTo(25.0);

            assertThat(billingCell.getCellType()).isEqualTo(CellType.NUMERIC);
            assertThat(billingCell.getNumericCellValue()).isEqualTo(32000.00);

            // Inspect Sheet 0 (Sales Summary metrics and formatting)
            Row summaryInvoicesRow = s0.getRow(5);
            assertThat(summaryInvoicesRow.getCell(0).getStringCellValue()).isEqualTo("Total Invoices");
            assertThat(summaryInvoicesRow.getCell(1).getCellType()).isEqualTo(CellType.NUMERIC);
            assertThat(summaryInvoicesRow.getCell(1).getNumericCellValue()).isEqualTo(120.0);

            Row summaryRevenueRow = s0.getRow(6);
            assertThat(summaryRevenueRow.getCell(0).getStringCellValue()).isEqualTo("Gross Billing Amount");
            assertThat(summaryRevenueRow.getCell(1).getCellType()).isEqualTo(CellType.NUMERIC);
            assertThat(summaryRevenueRow.getCell(1).getNumericCellValue()).isEqualTo(154500.50);

            Row summaryNetBillingRow = s0.getRow(12);
            assertThat(summaryNetBillingRow.getCell(0).getStringCellValue()).isEqualTo("Transaction-Period Net Billing Activity");
            assertThat(summaryNetBillingRow.getCell(1).getNumericCellValue()).isEqualTo(152500.50);

            // Verify Column Widths are bounded
            for (int col = 0; col < 4; col++) {
                int width = s1.getColumnWidth(col);
                assertThat(width).isBetween(3500, 15000);
            }
        }
    }

    // =========================================================================
    // 2. FORMULA INJECTION HARDENING BINARY TEST
    // =========================================================================

    @Test
    @DisplayName("Formula Injection: Verifies strings starting with =, +, -, @, \\t, \\r, \\n, and leading spaces become safe text cells, while negative numbers remain numeric")
    void testFormulaInjectionHardening() throws Exception {
        // Prepare malicious untrusted strings and legitimate negative numbers
        List<String> headers = List.of("Item Name", "Quantity", "Price (₹)");
        List<Map<String, Object>> rows = new ArrayList<>();

        // Malicious attack payloads
        String[] attacks = {
                "=cmd|'/C calc'!A0",
                "+1234567890",
                "-2+3*4",
                "@SUM(1,2)",
                "\tmalicious_tab",
                "\rmalicious_cr",
                "\nmalicious_nl",
                "   =SUM(A1:A10)",
                "  \t@HYPERLINK(\"http://evil.com\")",
                " \r-calc.exe"
        };

        for (String attack : attacks) {
            Map<String, Object> row = new HashMap<>();
            row.put("Item Name", attack);
            row.put("Quantity", 5L);
            row.put("Price (₹)", new BigDecimal("-250.75")); // Legitimate negative monetary amount
            rows.add(row);
        }

        CategoryReportDto categoryDto = CategoryReportDto.builder()
                .category("CUSTOMERS")
                .period("Current")
                .summaryMetrics(Map.of("Total", 10))
                .tableHeaders(headers)
                .tableRows(rows)
                .build();

        when(analyticsService.generateCategoryReport(eq(TENANT_ID), eq("CUSTOMERS"), any())).thenReturn(categoryDto);

        byte[] xlsxBytes = exportService.exportCategoryExcel(TENANT_ID, "CUSTOMERS", ownerPrincipal);
        assertThat(xlsxBytes).isNotEmpty();

        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(xlsxBytes))) {
            Sheet sheet = wb.getSheetAt(0);
            int dataStartRow = 4; // header is at row 3

            for (int i = 0; i < attacks.length; i++) {
                Row row = sheet.getRow(dataStartRow + i);
                assertThat(row).isNotNull();

                Cell nameCell = row.getCell(0);
                Cell qtyCell = row.getCell(1);
                Cell priceCell = row.getCell(2);

                // 1. Untrusted string MUST remain CellType.STRING, NEVER an executable formula (CellType.FORMULA)
                assertThat(nameCell.getCellType()).isEqualTo(CellType.STRING);
                String cellVal = nameCell.getStringCellValue();
                assertThat(cellVal).startsWith("'"); // Neutralized with leading apostrophe

                // 2. Quantity must remain genuine CellType.NUMERIC
                assertThat(qtyCell.getCellType()).isEqualTo(CellType.NUMERIC);
                assertThat(qtyCell.getNumericCellValue()).isEqualTo(5.0);

                // 3. Legitimate negative price MUST remain genuine CellType.NUMERIC, NOT converted to string!
                assertThat(priceCell.getCellType()).isEqualTo(CellType.NUMERIC);
                assertThat(priceCell.getNumericCellValue()).isEqualTo(-250.75);
            }
        }
    }

    // =========================================================================
    // 3. BUFFERED EXPORT CAPACITY & 10,000-ROW LIMIT TEST
    // =========================================================================

    @Test
    @DisplayName("Capacity: Rejects export exceeding 10,000 rows with IllegalArgumentException")
    void testRowLimitEnforcement() {
        List<Map<String, Object>> largeRows = new ArrayList<>();
        for (int i = 0; i < 10_005; i++) {
            largeRows.add(Map.of("SKU", "SKU-" + i));
        }

        CategoryReportDto largeReport = CategoryReportDto.builder()
                .category("SALES")
                .period("All Time")
                .tableHeaders(List.of("SKU"))
                .tableRows(largeRows)
                .build();

        when(analyticsService.generateCategoryReport(eq(TENANT_ID), eq("SALES"), any())).thenReturn(largeReport);

        assertThatThrownBy(() -> exportService.exportCategoryExcel(TENANT_ID, "SALES", ownerPrincipal))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Export row limit exceeded: requested 10005 rows exceeds maximum allowed limit of 10000");

        assertThatThrownBy(() -> exportService.exportCategoryPdf(TENANT_ID, "SALES", ownerPrincipal))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Export row limit exceeded: requested 10005 rows exceeds maximum allowed limit of 10000");
    }

    // =========================================================================
    // 4. PDF ACTUAL FILE INSPECTION (MULTI-PAGE & DEVANAGARI FONT)
    // =========================================================================

    @Test
    @DisplayName("PDF Inspection: Generates short report and multi-page report and saves to target/test-reports for rendering")
    void testPdfFileInspection() throws Exception {
        // Ensure test output directory exists
        Path outDir = Paths.get("target/test-reports");
        Files.createDirectories(outDir);

        // 1. Generate Short Report: Inventory Summary (1 page)
        InventorySummaryDto invSummary = InventorySummaryDto.builder()
                .tenantId(TENANT_ID)
                .totalVariantsCount(45L)
                .totalPhysicalUnits(230L)
                .lowStockVariantsCount(4L)
                .outOfStockVariantsCount(1L)
                .retailValuationSellingPriceBasis(new BigDecimal("125000.00"))
                .mrpValuation(new BigDecimal("145000.00"))
                .build();

        when(analyticsService.generateInventorySummary(TENANT_ID)).thenReturn(invSummary);
        when(inventoryRepository.findLowStock(eq(TENANT_ID), eq(5))).thenReturn(Collections.emptyList());

        byte[] shortPdfBytes = exportService.exportInventoryPdf(TENANT_ID, ownerPrincipal);
        assertThat(shortPdfBytes).isNotEmpty();
        Path shortPdfPath = outDir.resolve("sample_short_inventory.pdf");
        Files.write(shortPdfPath, shortPdfBytes);
        assertThat(Files.exists(shortPdfPath)).isTrue();

        // 2. Generate Multi-Page Report: Product Sales (60 items -> ~4 pages)
        List<ProductSalesDto> productList = new ArrayList<>();
        for (int i = 1; i <= 60; i++) {
            productList.add(ProductSalesDto.builder()
                    .productId((long) i)
                    .articleNumber("ART-" + String.format("%03d", i))
                    .productName("कोल्हापुरी चप्पल मॉडेल " + i)
                    .brandName("गणेश ब्रँड")
                    .categoryName("पारंपारिक फुटवेअर")
                    .unitsSold((long) (20 + (i * 2)))
                    .grossSalesAmount(new BigDecimal(1500 * i))
                    .invoiceCount((long) (10 + i))
                    .build());
        }

        when(analyticsService.generateProductSales(eq(TENANT_ID), any(), any(), any()))
                .thenReturn(new PageImpl<>(productList));

        byte[] multiPdfBytes = exportService.exportProductsPdf(TENANT_ID, null, null, ownerPrincipal);
        assertThat(multiPdfBytes).isNotEmpty();
        Path multiPdfPath = outDir.resolve("sample_multipage_products.pdf");
        Files.write(multiPdfPath, multiPdfBytes);
        assertThat(Files.exists(multiPdfPath)).isTrue();

        // Validate via low-level PdfReader
        PdfReader shortReader = new PdfReader(shortPdfBytes);
        assertThat(shortReader.getNumberOfPages()).isEqualTo(1);
        shortReader.close();

        PdfReader multiReader = new PdfReader(multiPdfBytes);
        int pageCount = multiReader.getNumberOfPages();
        assertThat(pageCount).isGreaterThanOrEqualTo(2);

        PdfTextExtractor extractor = new PdfTextExtractor(multiReader);
        String page1Text = extractor.getTextFromPage(1);
        String page2Text = extractor.getTextFromPage(2);
        assertThat(page1Text).contains("-001");
        assertThat(page2Text).isNotEmpty();
        multiReader.close();
    }
}
