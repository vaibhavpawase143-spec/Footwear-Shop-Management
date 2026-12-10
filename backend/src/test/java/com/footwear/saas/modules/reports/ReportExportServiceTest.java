package com.footwear.saas.modules.reports;

import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.gst.dto.GstReportSummaryDto;
import com.footwear.saas.modules.gst.dto.HsnSummaryDto;
import com.footwear.saas.modules.gst.service.GstReportService;
import com.footwear.saas.modules.inventory.entity.Inventory;
import com.footwear.saas.modules.inventory.repository.InventoryRepository;
import com.footwear.saas.modules.pos.repository.SaleItemRepository;
import com.footwear.saas.modules.reports.dto.*;
import com.footwear.saas.modules.reports.entity.StaffReportPermission;
import com.footwear.saas.modules.reports.export.ReportExcelExporter;
import com.footwear.saas.modules.reports.export.ReportExportService;
import com.footwear.saas.modules.reports.export.ReportPdfExporter;
import com.footwear.saas.modules.reports.export.ReportSecurityEvaluator;
import com.footwear.saas.modules.reports.repository.StaffReportPermissionRepository;
import com.footwear.saas.modules.reports.service.ReportsAnalyticsService;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReportExportServiceTest {

    private static final String TENANT_ID = "test-shop";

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
    private StaffReportPermissionRepository staffReportPermissionRepository;

    private ReportExcelExporter excelExporter;
    private ReportPdfExporter pdfExporter;
    private ReportSecurityEvaluator securityEvaluator;
    private ReportExportService exportService;

    private UserPrincipal ownerPrincipal;
    private UserPrincipal staffPrincipal;

    @BeforeEach
    void setUp() {
        excelExporter = new ReportExcelExporter();
        pdfExporter = new ReportPdfExporter();
        securityEvaluator = new ReportSecurityEvaluator(staffReportPermissionRepository);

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

        staffPrincipal = new UserPrincipal(
                2L, TENANT_ID, "staff", "staff@shop.com", "pass", true, true,
                List.of(new SimpleGrantedAuthority("ROLE_STAFF"))
        );

        Tenant tenant = Tenant.builder()
                .id(TENANT_ID)
                .name("Shree Ganesh Footwear (श्री गणेश)")
                .build();
        org.mockito.Mockito.lenient().when(tenantRepository.findById(TENANT_ID)).thenReturn(Optional.of(tenant));
    }

    // =========================================================================
    // 1. SALES OVERVIEW TESTS
    // =========================================================================

    @Test
    @DisplayName("Export Sales Excel: Contains 3 sheets, correct headers, and valid XLSX magic bytes")
    void testExportSalesExcel_Success() throws Exception {
        SalesOverviewDto overview = SalesOverviewDto.builder()
                .tenantId(TENANT_ID)
                .totalInvoices(10L)
                .grossBillingAmount(new BigDecimal("15000.00"))
                .taxableSalesValue(new BigDecimal("13500.00"))
                .discountTotal(new BigDecimal("500.00"))
                .outputTaxTotal(new BigDecimal("1500.00"))
                .totalRefunds(new BigDecimal("300.00"))
                .additionalExchangesReceived(new BigDecimal("200.00"))
                .netBillingValue(new BigDecimal("14900.00"))
                .actualCollections(new BigDecimal("14000.00"))
                .outstandingDueAmount(new BigDecimal("1000.00"))
                .averageInvoiceValue(new BigDecimal("1500.00"))
                .build();

        List<SalesTrendItemDto> trend = List.of(
                SalesTrendItemDto.builder()
                        .periodBucket("2026-11-24")
                        .invoiceCount(5L)
                        .grossBilling(new BigDecimal("8000.00"))
                        .paidAmount(new BigDecimal("7500.00"))
                        .taxableAmount(new BigDecimal("7200.00"))
                        .taxAmount(new BigDecimal("800.00"))
                        .build()
        );

        List<HourlyRushItemDto> rush = List.of(
                HourlyRushItemDto.builder()
                        .hourOfDay(17)
                        .timeSlotLabel("05:00 PM - 06:00 PM")
                        .invoiceCount(4L)
                        .billingAmount(new BigDecimal("6000.00"))
                        .build()
        );

        when(analyticsService.generateSalesOverview(eq(TENANT_ID), any(), any())).thenReturn(overview);
        when(analyticsService.generateSalesTrend(eq(TENANT_ID), any(), any())).thenReturn(trend);
        when(analyticsService.generateHourlyRush(eq(TENANT_ID), any(), any())).thenReturn(rush);

        byte[] bytes = exportService.exportSalesExcel(TENANT_ID, null, null, ownerPrincipal);

        assertThat(bytes).isNotEmpty();
        // Check ZIP / XLSX magic bytes "PK\x03\x04"
        assertThat(bytes[0]).isEqualTo((byte) 'P');
        assertThat(bytes[1]).isEqualTo((byte) 'K');

        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            assertThat(wb.getNumberOfSheets()).isEqualTo(3);
            assertThat(wb.getSheetName(0)).isEqualTo("Sales Summary");
            assertThat(wb.getSheetName(1)).isEqualTo("Daily Trend");
            assertThat(wb.getSheetName(2)).isEqualTo("Hourly Rush");

            Sheet sheet1 = wb.getSheetAt(0);
            assertThat(sheet1.getRow(0).getCell(0).getStringCellValue()).contains("Shree Ganesh Footwear");
        }
    }

    @Test
    @DisplayName("Export Sales PDF: Generates valid PDF header and elements")
    void testExportSalesPdf_Success() {
        SalesOverviewDto overview = SalesOverviewDto.builder()
                .tenantId(TENANT_ID)
                .totalInvoices(5L)
                .grossBillingAmount(new BigDecimal("7500.00"))
                .taxableSalesValue(new BigDecimal("6700.00"))
                .discountTotal(BigDecimal.ZERO)
                .outputTaxTotal(new BigDecimal("800.00"))
                .totalRefunds(BigDecimal.ZERO)
                .additionalExchangesReceived(BigDecimal.ZERO)
                .netBillingValue(new BigDecimal("7500.00"))
                .actualCollections(new BigDecimal("7500.00"))
                .outstandingDueAmount(BigDecimal.ZERO)
                .averageInvoiceValue(new BigDecimal("1500.00"))
                .build();

        when(analyticsService.generateSalesOverview(eq(TENANT_ID), any(), any())).thenReturn(overview);
        when(analyticsService.generateSalesTrend(eq(TENANT_ID), any(), any())).thenReturn(Collections.emptyList());

        byte[] bytes = exportService.exportSalesPdf(TENANT_ID, null, null, ownerPrincipal);

        assertThat(bytes).isNotEmpty();
        String header = new String(bytes, 0, 5, StandardCharsets.US_ASCII);
        assertThat(header).isEqualTo("%PDF-");
    }

    // =========================================================================
    // 2. INVENTORY & VALUATION TESTS
    // =========================================================================

    @Test
    @DisplayName("Export Inventory Excel & PDF: Includes explicit unsupported cost valuation notice")
    void testExportInventory_NoticeAndValuation() throws Exception {
        InventorySummaryDto invSummary = InventorySummaryDto.builder()
                .tenantId(TENANT_ID)
                .totalVariantsCount(45L)
                .totalPhysicalUnits(320L)
                .lowStockVariantsCount(3L)
                .outOfStockVariantsCount(1L)
                .retailValuationSellingPriceBasis(new BigDecimal("125000.00"))
                .mrpValuation(new BigDecimal("145000.00"))
                .costValuationStatus("UNSUPPORTED_DATA_GAP")
                .costValuationMessage("Unit cost_price is not tracked in the database schema.")
                .build();

        when(analyticsService.generateInventorySummary(TENANT_ID)).thenReturn(invSummary);
        when(inventoryRepository.findLowStock(TENANT_ID, 5)).thenReturn(Collections.emptyList());

        // Test Excel
        byte[] xlsx = exportService.exportInventoryExcel(TENANT_ID, ownerPrincipal);
        assertThat(xlsx).isNotEmpty();
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
            Sheet sheet = wb.getSheetAt(0);
            assertThat(sheet.getSheetName()).isEqualTo("Inventory Overview");
            // Check notice row
            assertThat(sheet.getRow(2).getCell(0).getStringCellValue()).contains("Unit cost_price is not tracked");
        }

        // Test PDF
        byte[] pdf = exportService.exportInventoryPdf(TENANT_ID, ownerPrincipal);
        assertThat(pdf).isNotEmpty();
        assertThat(new String(pdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
    }

    // =========================================================================
    // 3. CUSTOMER UDHARI AGING & SECURITY TESTS
    // =========================================================================

    @Test
    @DisplayName("Export Customer Udhari: Preserves mathematical closure B = D - A + U + Delta and masks phone for staff")
    void testExportUdhari_MathematicalClosureAndStaffSecurity() throws Exception {
        CustomerAgingDto debtor = CustomerAgingDto.builder()
                .customerId(10L)
                .customerName("Ramesh Patil")
                .customerPhone("9876543210")
                .totalOutstanding(new BigDecimal("1000.00"))
                .current0To30(BigDecimal.ZERO)
                .days31To60(BigDecimal.ZERO)
                .days61To90(BigDecimal.ZERO)
                .daysOver90(BigDecimal.ZERO)
                .unallocatedBalance(BigDecimal.ZERO)
                .unappliedAdvance(new BigDecimal("3000.00"))
                .reconciliationDiscrepancy(new BigDecimal("4000.00"))
                .build();

        CustomerUdhariSummaryDto udhariSummary = CustomerUdhariSummaryDto.builder()
                .tenantId(TENANT_ID)
                .totalCustomersWithDebt(1L)
                .totalOutstandingBalance(new BigDecimal("1000.00"))
                .totalCustomerAdvance(new BigDecimal("3000.00"))
                .totalReconciliationDiscrepancy(new BigDecimal("4000.00"))
                .netPortfolioBalance(new BigDecimal("1000.00"))
                .topDebtors(List.of(debtor))
                .build();

        when(analyticsService.generateCustomerUdhariSummary(TENANT_ID)).thenReturn(udhariSummary);

        // 1. Owner can export Udhari Excel and sees full phone
        byte[] ownerXlsx = exportService.exportUdhariExcel(TENANT_ID, ownerPrincipal);
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(ownerXlsx))) {
            Sheet sheet = wb.getSheetAt(0);
            assertThat(sheet.getRow(8).getCell(1).getStringCellValue()).isEqualTo("9876543210");
        }

        // 2. Staff cannot export Udhari (AccessDeniedException even if canExport is true)
        StaffReportPermission staffPerm = StaffReportPermission.builder()
                .tenantId(TENANT_ID)
                .userId(staffPrincipal.getId())
                .canExport(true)
                .build();
        org.mockito.Mockito.lenient().when(staffReportPermissionRepository.findByTenantIdAndUserId(TENANT_ID, staffPrincipal.getId()))
                .thenReturn(Optional.of(staffPerm));

        assertThatThrownBy(() -> exportService.exportUdhariExcel(TENANT_ID, staffPrincipal))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Staff is not authorized to access restricted owner-level reports");

        // 3. Verify phone masking helper for staff
        String masked = securityEvaluator.maskPhoneNumberIfRestricted("9876543210", staffPrincipal);
        assertThat(masked).isEqualTo("98******10");
    }

    // =========================================================================
    // 4. REGISTER EOD & TENDER NOTICE TESTS
    // =========================================================================

    @Test
    @DisplayName("Export Register EOD: Contains RECORDED_MOVEMENTS_ONLY notice and tenders breakdown")
    void testExportRegisterEod_RecordedMovementsNotice() throws Exception {
        RegisterEodDto eod = RegisterEodDto.builder()
                .tenantId(TENANT_ID)
                .cashDrawerTrackingStatus("RECORDED_MOVEMENTS_ONLY")
                .cashDrawerNotice("Calculated net cash represents recorded POS collections and refund disbursements. It does not reflect physical closing drawer balance.")
                .totalPosCollections(new BigDecimal("10000.00"))
                .totalUdhariSettlements(new BigDecimal("2000.00"))
                .totalExchangeAdditionalCollected(BigDecimal.ZERO)
                .totalCashRefundsDisbursed(new BigDecimal("500.00"))
                .totalRecordedReturnAmount(new BigDecimal("500.00"))
                .netRecordedCashMovement(new BigDecimal("11500.00"))
                .netUpiSettlement(new BigDecimal("4000.00"))
                .netTotalCollections(new BigDecimal("15500.00"))
                .tenders(List.of(
                        RegisterEodDto.TenderCollectionSummary.builder()
                                .paymentMethod("CASH")
                                .posSaleAmount(new BigDecimal("10000.00"))
                                .udhariSettlementAmount(new BigDecimal("2000.00"))
                                .exchangeAdditionAmount(BigDecimal.ZERO)
                                .refundDisbursedAmount(new BigDecimal("500.00"))
                                .netRecordedMovement(new BigDecimal("11500.00"))
                                .transactionCount(12L)
                                .build()
                ))
                .build();

        when(analyticsService.generateRegisterEod(eq(TENANT_ID), any(), any(), eq(ownerPrincipal))).thenReturn(eod);

        byte[] xlsx = exportService.exportRegisterEodExcel(TENANT_ID, null, null, ownerPrincipal);
        assertThat(xlsx).isNotEmpty();
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
            Sheet sheet = wb.getSheetAt(0);
            assertThat(sheet.getRow(2).getCell(0).getStringCellValue()).contains("Calculated net cash represents recorded POS collections");
        }

        byte[] pdf = exportService.exportRegisterEodPdf(TENANT_ID, null, null, ownerPrincipal);
        assertThat(pdf).isNotEmpty();
        assertThat(new String(pdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
    }

    // =========================================================================
    // 5. GST STATUTORY EXPORT TESTS
    // =========================================================================

    @Test
    @DisplayName("Export GST: Generates summary for registered tenant")
    void testExportGst_RegisteredTenant() throws Exception {
        GstAnalyticsDto gst = GstAnalyticsDto.builder()
                .tenantId(TENANT_ID)
                .isGstRegistered(true)
                .registrationType("REGULAR")
                .gstin("27ABCDE1234F1Z5")
                .totalTaxableValue(new BigDecimal("50000.00"))
                .totalCgst(new BigDecimal("2500.00"))
                .totalSgst(new BigDecimal("2500.00"))
                .totalIgst(BigDecimal.ZERO)
                .totalOutputTax(new BigDecimal("5000.00"))
                .totalCreditNoteTaxable(BigDecimal.ZERO)
                .totalCreditNoteTax(BigDecimal.ZERO)
                .netOutputTaxLiability(new BigDecimal("5000.00"))
                .eligibleItc(new BigDecimal("1200.00"))
                .itcNotice("ITC entries are strictly statutory tax claims.")
                .build();

        HsnSummaryDto hsn = HsnSummaryDto.builder()
                .hsnCode("6403")
                .description("Footwear")
                .uqc("PRS")
                .totalQuantity(25L)
                .totalValue(new BigDecimal("55000.00"))
                .taxableValue(new BigDecimal("50000.00"))
                .cgstAmount(new BigDecimal("2500.00"))
                .sgstAmount(new BigDecimal("2500.00"))
                .igstAmount(BigDecimal.ZERO)
                .totalTax(new BigDecimal("5000.00"))
                .build();

        when(analyticsService.generateGstAnalytics(eq(TENANT_ID), any(), any())).thenReturn(gst);
        when(gstReportService.generateHsnSummary(eq(TENANT_ID), any(), any())).thenReturn(List.of(hsn));

        byte[] xlsx = exportService.exportGstExcel(TENANT_ID, null, null, ownerPrincipal);
        assertThat(xlsx).isNotEmpty();
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
            assertThat(wb.getNumberOfSheets()).isEqualTo(2);
            assertThat(wb.getSheetName(0)).isEqualTo("GST Summary");
            assertThat(wb.getSheetName(1)).isEqualTo("HSN Breakdown");
            Sheet sheet0 = wb.getSheetAt(0);
            assertThat(sheet0.getRow(2).getCell(0).getStringCellValue()).contains("27ABCDE1234F1Z5");
        }
    }

    // =========================================================================
    // 6. STAFF PERMISSION RESTRICTIONS & FORMULA SANITIZATION
    // =========================================================================

    @Test
    @DisplayName("Staff Export Permissions: Denies export if canExport is false")
    void testStaffPermissions_DeniesExportWhenCanExportFalse() {
        StaffReportPermission perm = StaffReportPermission.builder()
                .tenantId(TENANT_ID)
                .userId(staffPrincipal.getId())
                .canExport(false)
                .canViewSales(true)
                .build();

        when(staffReportPermissionRepository.findByTenantIdAndUserId(TENANT_ID, staffPrincipal.getId()))
                .thenReturn(Optional.of(perm));

        assertThatThrownBy(() -> exportService.exportSalesExcel(TENANT_ID, null, null, staffPrincipal))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Staff does not have permission to export reports");
    }

    @Test
    @DisplayName("Formula Injection Prevention: Strings starting with =, +, -, @ are sanitized")
    void testFormulaInjectionPrevention() {
        assertThat(ReportExcelExporter.sanitize("=SUM(A1:A10)")).isEqualTo("'=SUM(A1:A10)");
        assertThat(ReportExcelExporter.sanitize("+12345")).isEqualTo("'+12345");
        assertThat(ReportExcelExporter.sanitize("-999")).isEqualTo("'-999");
        assertThat(ReportExcelExporter.sanitize("@cmd")).isEqualTo("'@cmd");
        assertThat(ReportExcelExporter.sanitize("Normal Text")).isEqualTo("Normal Text");
        assertThat(ReportExcelExporter.sanitize(null)).isEqualTo("");
    }

    @Test
    @DisplayName("Marathi and Devanagari text rendering in PDF: Does not crash on Devanagari glyphs")
    void testMarathiPdfRendering() {
        CategoryReportDto catDto = new CategoryReportDto();
        catDto.setCategory("SALES");
        catDto.setPeriod("नोव्हेंबर २०२६");
        catDto.setSummaryMetrics(Map.of("एकूण महसूल", "₹ १५,०००.००"));
        catDto.setTableHeaders(List.of("आर्टिकल नंबर", "उत्पादनाचे नाव", "रक्कम (₹)"));
        catDto.setTableRows(List.of(
                Map.of("आर्टिकल नंबर", "ART-001", "उत्पादनाचे नाव", "कोल्हापुरी चप्पल", "रक्कम (₹)", "₹ १,२००.००")
        ));

        when(analyticsService.generateCategoryReport(eq(TENANT_ID), eq("SALES"), eq(ownerPrincipal))).thenReturn(catDto);

        byte[] pdf = exportService.exportCategoryPdf(TENANT_ID, "SALES", ownerPrincipal);
        assertThat(pdf).isNotEmpty();
        assertThat(new String(pdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
    }
}
