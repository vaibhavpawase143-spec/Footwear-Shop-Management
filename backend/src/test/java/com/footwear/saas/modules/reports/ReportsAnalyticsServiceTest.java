package com.footwear.saas.modules.reports;

import com.footwear.saas.modules.auth.entity.Role;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.catalog.entity.Product;
import com.footwear.saas.modules.catalog.entity.ProductVariant;
import com.footwear.saas.modules.catalog.repository.ProductRepository;
import com.footwear.saas.modules.catalog.repository.ProductVariantRepository;
import com.footwear.saas.modules.customer.entity.Customer;
import com.footwear.saas.modules.customer.entity.CustomerLedgerEntry;
import com.footwear.saas.modules.customer.repository.CustomerLedgerEntryRepository;
import com.footwear.saas.modules.customer.repository.CustomerPaymentRepository;
import com.footwear.saas.modules.customer.repository.CustomerRepository;
import com.footwear.saas.modules.gst.dto.GstReportSummaryDto;
import com.footwear.saas.modules.gst.dto.ShopGstSettingDto;
import com.footwear.saas.modules.gst.service.GstReportService;
import com.footwear.saas.modules.gst.service.GstSettingsService;
import com.footwear.saas.modules.inventory.entity.Inventory;
import com.footwear.saas.modules.inventory.repository.InventoryRepository;
import com.footwear.saas.modules.pos.entity.Sale;
import com.footwear.saas.modules.pos.repository.SaleItemRepository;
import com.footwear.saas.modules.pos.repository.SalePaymentRepository;
import com.footwear.saas.modules.pos.repository.SaleRepository;
import com.footwear.saas.modules.reports.dto.*;
import com.footwear.saas.modules.reports.entity.BusinessPerformanceScore;
import com.footwear.saas.modules.reports.entity.StaffReportPermission;
import com.footwear.saas.modules.reports.repository.BusinessPerformanceScoreRepository;
import com.footwear.saas.modules.reports.repository.StaffReportPermissionRepository;
import com.footwear.saas.modules.reports.repository.projection.*;
import com.footwear.saas.modules.reports.service.BusinessPerformanceScoreService;
import com.footwear.saas.modules.reports.service.ReportsAnalyticsService;
import com.footwear.saas.modules.returns.repository.ExchangeItemRepository;
import com.footwear.saas.modules.returns.repository.ProductReturnRepository;
import com.footwear.saas.modules.returns.repository.ReturnItemRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ReportsAnalyticsServiceTest {

    @Mock private SaleRepository saleRepository;
    @Mock private SaleItemRepository saleItemRepository;
    @Mock private SalePaymentRepository salePaymentRepository;
    @Mock private ProductRepository productRepository;
    @Mock private ProductVariantRepository variantRepository;
    @Mock private InventoryRepository inventoryRepository;
    @Mock private ProductReturnRepository returnRepository;
    @Mock private ReturnItemRepository returnItemRepository;
    @Mock private ExchangeItemRepository exchangeItemRepository;
    @Mock private CustomerRepository customerRepository;
    @Mock private CustomerPaymentRepository customerPaymentRepository;
    @Mock private CustomerLedgerEntryRepository customerLedgerEntryRepository;
    @Mock private StaffReportPermissionRepository permissionRepository;
    @Mock private GstSettingsService gstSettingsService;
    @Mock private GstReportService gstReportService;
    @Mock private BusinessPerformanceScoreRepository scoreRepository;

    private Clock fixedClock;
    private ReportsAnalyticsService analyticsService;
    private BusinessPerformanceScoreService scoreService;

    private static final String TENANT_ID = "tenant-footwear-101";
    private static final Instant NOW = Instant.parse("2026-11-23T12:00:00Z");

    @BeforeEach
    void setUp() {
        fixedClock = Clock.fixed(NOW, ZoneId.of("Asia/Kolkata"));
        analyticsService = new ReportsAnalyticsService(
                saleRepository,
                saleItemRepository,
                salePaymentRepository,
                productRepository,
                variantRepository,
                inventoryRepository,
                returnRepository,
                returnItemRepository,
                exchangeItemRepository,
                customerRepository,
                customerPaymentRepository,
                customerLedgerEntryRepository,
                permissionRepository,
                gstSettingsService,
                gstReportService,
                fixedClock
        );

        scoreService = new BusinessPerformanceScoreService(
                scoreRepository,
                saleRepository,
                productRepository,
                inventoryRepository,
                customerRepository,
                new com.fasterxml.jackson.databind.ObjectMapper(),
                fixedClock
        );
    }

    // =========================================================================
    // SALES OVERVIEW TESTS
    // =========================================================================

    @Test
    @DisplayName("Sales Overview: Safe handling of empty date range with zero sales (no division by zero)")
    void testSalesOverview_EmptyDateRange() {
        when(saleRepository.aggregateSalesOverview(eq(TENANT_ID), any(), any())).thenReturn(null);
        when(returnRepository.aggregateReturnSummary(eq(TENANT_ID), any(), any())).thenReturn(null);

        SalesOverviewDto dto = analyticsService.generateSalesOverview(TENANT_ID, null, null);

        assertThat(dto).isNotNull();
        assertThat(dto.getTotalInvoices()).isEqualTo(0L);
        assertThat(dto.getGrossBillingAmount()).isEqualTo(BigDecimal.ZERO);
        assertThat(dto.getAverageInvoiceValue()).isEqualTo(BigDecimal.ZERO);
        assertThat(dto.getNetBillingValue()).isEqualTo(BigDecimal.ZERO);
        assertThat(dto.getCogsStatus()).isEqualTo("UNSUPPORTED_DATA_GAP");
        assertThat(dto.getProfitStatus()).isEqualTo("UNSUPPORTED_DATA_GAP");
    }

    @Test
    @DisplayName("Sales Overview: One completed sale calculates gross, taxable, discounts, tax and AOV")
    void testSalesOverview_OneCompletedSale() {
        SalesOverviewProjection salesProj = mock(SalesOverviewProjection.class);
        when(salesProj.getTotalInvoices()).thenReturn(1L);
        when(salesProj.getGrossBillingAmount()).thenReturn(new BigDecimal("1180.00"));
        when(salesProj.getTaxableSalesValue()).thenReturn(new BigDecimal("1000.00"));
        when(salesProj.getDiscountTotal()).thenReturn(new BigDecimal("50.00"));
        when(salesProj.getOutputTaxTotal()).thenReturn(new BigDecimal("180.00"));
        when(salesProj.getPaidAmountTotal()).thenReturn(new BigDecimal("1180.00"));
        when(salesProj.getDueAmountTotal()).thenReturn(BigDecimal.ZERO);

        when(saleRepository.aggregateSalesOverview(eq(TENANT_ID), any(), any())).thenReturn(salesProj);
        when(returnRepository.aggregateReturnSummary(eq(TENANT_ID), any(), any())).thenReturn(null);

        SalesOverviewDto dto = analyticsService.generateSalesOverview(TENANT_ID, null, null);

        assertThat(dto.getTotalInvoices()).isEqualTo(1L);
        assertThat(dto.getGrossBillingAmount()).isEqualByComparingTo("1180.00");
        assertThat(dto.getTaxableSalesValue()).isEqualByComparingTo("1000.00");
        assertThat(dto.getDiscountTotal()).isEqualByComparingTo("50.00");
        assertThat(dto.getOutputTaxTotal()).isEqualByComparingTo("180.00");
        assertThat(dto.getAverageInvoiceValue()).isEqualByComparingTo("1180.00");
        assertThat(dto.getNetBillingValue()).isEqualByComparingTo("1180.00");
    }

    @Test
    @DisplayName("Sales Overview: Multiple completed sales aggregate correctly")
    void testSalesOverview_MultipleCompletedSales() {
        SalesOverviewProjection salesProj = mock(SalesOverviewProjection.class);
        when(salesProj.getTotalInvoices()).thenReturn(5L);
        when(salesProj.getGrossBillingAmount()).thenReturn(new BigDecimal("10000.00"));
        when(salesProj.getPaidAmountTotal()).thenReturn(new BigDecimal("8000.00"));
        when(salesProj.getDueAmountTotal()).thenReturn(new BigDecimal("2000.00"));

        when(saleRepository.aggregateSalesOverview(eq(TENANT_ID), any(), any())).thenReturn(salesProj);
        when(returnRepository.aggregateReturnSummary(eq(TENANT_ID), any(), any())).thenReturn(null);

        SalesOverviewDto dto = analyticsService.generateSalesOverview(TENANT_ID, null, null);

        assertThat(dto.getTotalInvoices()).isEqualTo(5L);
        assertThat(dto.getGrossBillingAmount()).isEqualByComparingTo("10000.00");
        assertThat(dto.getAverageInvoiceValue()).isEqualByComparingTo("2000.00");
        assertThat(dto.getActualCollections()).isEqualByComparingTo("8000.00");
        assertThat(dto.getOutstandingDueAmount()).isEqualByComparingTo("2000.00");
    }

    @Test
    @DisplayName("Sales Overview: Deducts customer returns and refunds to compute Net Billing Value")
    void testSalesOverview_RefundDeduction() {
        SalesOverviewProjection salesProj = mock(SalesOverviewProjection.class);
        when(salesProj.getTotalInvoices()).thenReturn(3L);
        when(salesProj.getGrossBillingAmount()).thenReturn(new BigDecimal("5000.00"));

        ReturnSummaryProjection returnProj = mock(ReturnSummaryProjection.class);
        when(returnProj.getNetRefundAmount()).thenReturn(new BigDecimal("800.00"));
        when(returnProj.getAdditionalPaymentAmount()).thenReturn(new BigDecimal("150.00"));

        when(saleRepository.aggregateSalesOverview(eq(TENANT_ID), any(), any())).thenReturn(salesProj);
        when(returnRepository.aggregateReturnSummary(eq(TENANT_ID), any(), any())).thenReturn(returnProj);

        SalesOverviewDto dto = analyticsService.generateSalesOverview(TENANT_ID, null, null);

        // Net Billing = 5000 - 800 + 150 = 4350.00
        assertThat(dto.getNetBillingValue()).isEqualByComparingTo("4350.00");
        assertThat(dto.getTotalRefunds()).isEqualByComparingTo("800.00");
        assertThat(dto.getAdditionalExchangesReceived()).isEqualByComparingTo("150.00");
    }

    @Test
    @DisplayName("Sales Overview: Half-open interval and Leap-year date range boundaries")
    void testSalesOverview_LeapYearDateRange() {
        Instant leapStart = Instant.parse("2024-02-29T00:00:00Z");
        Instant leapEnd = Instant.parse("2024-03-01T00:00:00Z");

        when(saleRepository.aggregateSalesOverview(eq(TENANT_ID), eq(leapStart), eq(leapEnd))).thenReturn(null);
        when(returnRepository.aggregateReturnSummary(eq(TENANT_ID), eq(leapStart), eq(leapEnd))).thenReturn(null);

        SalesOverviewDto dto = analyticsService.generateSalesOverview(TENANT_ID, leapStart, leapEnd);

        assertThat(dto.getPeriodStart()).isEqualTo(leapStart);
        assertThat(dto.getPeriodEnd()).isEqualTo(leapEnd);
        verify(saleRepository).aggregateSalesOverview(TENANT_ID, leapStart, leapEnd);
    }

    // =========================================================================
    // HOURLY RUSH & SALES TREND TESTS
    // =========================================================================

    @Test
    @DisplayName("Hourly Rush: Maps 24-hour distribution and fills non-rush hours with 0")
    void testHourlyRush_FillsStandardOperatingHours() {
        HourlyRushProjection p1 = mock(HourlyRushProjection.class);
        when(p1.getHourOfDay()).thenReturn(18); // 6 PM peak
        when(p1.getInvoiceCount()).thenReturn(12L);
        when(p1.getBillingAmount()).thenReturn(new BigDecimal("15400.00"));

        when(saleRepository.aggregateHourlyRush(eq(TENANT_ID), any(), any())).thenReturn(List.of(p1));

        List<HourlyRushItemDto> rush = analyticsService.generateHourlyRush(TENANT_ID, null, null);

        assertThat(rush).hasSize(14); // 9:00 to 22:00
        HourlyRushItemDto peak = rush.stream().filter(r -> r.getHourOfDay() == 18).findFirst().orElseThrow();
        assertThat(peak.getInvoiceCount()).isEqualTo(12L);
        assertThat(peak.getBillingAmount()).isEqualByComparingTo("15400.00");

        HourlyRushItemDto morning = rush.stream().filter(r -> r.getHourOfDay() == 9).findFirst().orElseThrow();
        assertThat(morning.getInvoiceCount()).isEqualTo(0L);
        assertThat(morning.getBillingAmount()).isEqualByComparingTo("0.00");
    }

    // =========================================================================
    // SALES VELOCITY TESTS
    // =========================================================================

    @Test
    @DisplayName("Sales Velocity: Calculates true net movement (Gross - Returned + Exchanged) not inventory > 15")
    void testProductVelocity_CalculatesNetMovement() {
        VariantSoldProjection sold1 = mock(VariantSoldProjection.class);
        when(sold1.getVariantId()).thenReturn(101L);
        when(sold1.getGrossUnitsSold()).thenReturn(25L);

        VariantReturnedProjection ret1 = mock(VariantReturnedProjection.class);
        when(ret1.getVariantId()).thenReturn(101L);
        when(ret1.getUnitsReturned()).thenReturn(2L);

        VariantExchangedProjection exc1 = mock(VariantExchangedProjection.class);
        when(exc1.getVariantId()).thenReturn(101L);
        when(exc1.getUnitsExchangedIn()).thenReturn(1L);

        when(saleItemRepository.aggregateSoldUnitsByVariant(eq(TENANT_ID), any(), any())).thenReturn(List.of(sold1));
        when(returnItemRepository.aggregateReturnedUnitsByVariant(eq(TENANT_ID), any(), any())).thenReturn(List.of(ret1));
        when(exchangeItemRepository.aggregateExchangedUnitsByVariant(eq(TENANT_ID), any(), any())).thenReturn(List.of(exc1));

        Product product = Product.builder().id(1L).name("Sneaker Pro").articleNumber("SNK-01").build();
        ProductVariant variant = ProductVariant.builder().id(101L).product(product).sku("SNK-01-42").sizeValue("42").color("Black").build();
        Inventory inv = Inventory.builder().id(501L).tenantId(TENANT_ID).variant(variant).quantity(3).build();

        when(inventoryRepository.findByTenantId(TENANT_ID)).thenReturn(List.of(inv));

        List<ProductVelocityDto> velocity = analyticsService.generateProductVelocity(TENANT_ID, null, null);

        assertThat(velocity).hasSize(1);
        ProductVelocityDto item = velocity.get(0);
        assertThat(item.getGrossUnitsSold()).isEqualTo(25L);
        assertThat(item.getUnitsReturned()).isEqualTo(2L);
        assertThat(item.getUnitsExchangedIn()).isEqualTo(1L);
        // Net = 25 - 2 + 1 = 24
        assertThat(item.getNetUnitsMoved()).isEqualTo(24L);
        assertThat(item.getVelocityClassification()).isEqualTo("FAST_MOVING");
        // Verify current inventory quantity (3) is NOT used as velocity proxy
        assertThat(item.getCurrentStockQuantity()).isEqualTo(3);
    }

    // =========================================================================
    // REGISTER EOD & COLLECTIONS TESTS
    // =========================================================================

    @Test
    @DisplayName("Register EOD: Real multi-tender aggregation eliminating synthetic 40/60 split")
    void testRegisterEod_RealTenderBreakdown() {
        PaymentMethodSummaryProjection posCash = mock(PaymentMethodSummaryProjection.class);
        when(posCash.getPaymentMethod()).thenReturn("CASH");
        when(posCash.getTotalAmount()).thenReturn(new BigDecimal("3500.00"));
        when(posCash.getPaymentCount()).thenReturn(4L);

        PaymentMethodSummaryProjection posUpi = mock(PaymentMethodSummaryProjection.class);
        when(posUpi.getPaymentMethod()).thenReturn("UPI");
        when(posUpi.getTotalAmount()).thenReturn(new BigDecimal("8200.00"));
        when(posUpi.getPaymentCount()).thenReturn(7L);

        PaymentMethodSummaryProjection udhariCash = mock(PaymentMethodSummaryProjection.class);
        when(udhariCash.getPaymentMethod()).thenReturn("CASH");
        when(udhariCash.getTotalAmount()).thenReturn(new BigDecimal("1000.00"));
        when(udhariCash.getPaymentCount()).thenReturn(1L);

        when(salePaymentRepository.aggregateSalePaymentsByMethod(eq(TENANT_ID), any(), any()))
                .thenReturn(List.of(posCash, posUpi));
        when(customerPaymentRepository.aggregateCustomerPaymentsByMethod(eq(TENANT_ID), any(), any()))
                .thenReturn(List.of(udhariCash));

        when(returnRepository.sumRefundsByMethod(eq(TENANT_ID), eq("CASH"), any(), any())).thenReturn(new BigDecimal("500.00"));
        when(returnRepository.sumRefundsByMethod(eq(TENANT_ID), eq("UPI"), any(), any())).thenReturn(BigDecimal.ZERO);

        when(returnRepository.sumExchangeAdditionsByMethod(eq(TENANT_ID), eq("CASH"), any(), any())).thenReturn(new BigDecimal("200.00"));
        when(returnRepository.sumExchangeAdditionsByMethod(eq(TENANT_ID), eq("UPI"), any(), any())).thenReturn(BigDecimal.ZERO);

        RegisterEodDto eod = analyticsService.generateRegisterEod(TENANT_ID, null, null, null);

        // Total POS = 3500 + 8200 = 11700
        assertThat(eod.getTotalPosCollections()).isEqualByComparingTo("11700.00");
        // Total Udhari settlements = 1000
        assertThat(eod.getTotalUdhariSettlements()).isEqualByComparingTo("1000.00");
        // Cash in drawer = POS Cash (3500) + Udhari Cash (1000) + Exchange Cash (200) - Cash Refund (500) = 4200.00
        assertThat(eod.getNetCashInDrawer()).isEqualByComparingTo("4200.00");
        // Net UPI = 8200
        assertThat(eod.getNetUpiSettlement()).isEqualByComparingTo("8200.00");
        // Net total = 4200 + 8200 = 12400.00
        assertThat(eod.getNetTotalCollections()).isEqualByComparingTo("12400.00");
    }

    // =========================================================================
    // CUSTOMER UDHARI & AGING RECONCILIATION TESTS
    // =========================================================================

    @Test
    @DisplayName("Customer Udhari: Strict FIFO aging reconciliation (Current + 31-60 + 61-90 + Over-90 == Total Outstanding)")
    void testCustomerUdhari_AgingReconciliation() {
        Customer customer = Customer.builder()
                .id(1L)
                .tenantId(TENANT_ID)
                .name("Ramesh Kumar")
                .phone("9876543210")
                .creditLimit(new BigDecimal("10000.00"))
                .currentBalance(new BigDecimal("4500.00")) // Net debt owed
                .build();

        when(customerRepository.countCustomersWithOutstandingBalance(TENANT_ID)).thenReturn(1L);
        when(customerRepository.getTotalOutstandingBalance(TENANT_ID)).thenReturn(new BigDecimal("4500.00"));
        when(customerRepository.getTotalCreditLimitForDebtors(TENANT_ID)).thenReturn(new BigDecimal("10000.00"));
        when(customerRepository.findByTenantIdAndCurrentBalanceGreaterThanOrderByCurrentBalanceDesc(eq(TENANT_ID), eq(BigDecimal.ZERO)))
                .thenReturn(List.of(customer));

        // Ledger history:
        // Debit 1: 100 days ago, 2000.00 (Over 90)
        // Debit 2: 45 days ago, 3000.00 (31-60)
        // Debit 3: 10 days ago, 1500.00 (Current 0-30)
        // Total Debits = 6500.00
        // Credit 1: 2000.00 (settles Debit 1 completely via FIFO)
        // Net unpaid = 4500.00: 3000 from Debit 2 (31-60 days) + 1500 from Debit 3 (0-30 days)
        Instant d100 = NOW.minus(100, ChronoUnit.DAYS);
        Instant d45 = NOW.minus(45, ChronoUnit.DAYS);
        Instant d10 = NOW.minus(10, ChronoUnit.DAYS);

        CustomerLedgerEntry debit1 = CustomerLedgerEntry.builder().entryType("DEBIT").amount(new BigDecimal("2000.00")).createdAt(d100).build();
        CustomerLedgerEntry debit2 = CustomerLedgerEntry.builder().entryType("DEBIT").amount(new BigDecimal("3000.00")).createdAt(d45).build();
        CustomerLedgerEntry debit3 = CustomerLedgerEntry.builder().entryType("DEBIT").amount(new BigDecimal("1500.00")).createdAt(d10).build();
        CustomerLedgerEntry credit1 = CustomerLedgerEntry.builder().entryType("CREDIT").amount(new BigDecimal("2000.00")).createdAt(d10).build();

        when(customerLedgerEntryRepository.findByTenantIdAndCustomerIdOrderByCreatedAtAsc(TENANT_ID, 1L))
                .thenReturn(List.of(debit1, debit2, debit3, credit1));

        CustomerUdhariSummaryDto summary = analyticsService.generateCustomerUdhariSummary(TENANT_ID);

        assertThat(summary.getTotalOutstandingBalance()).isEqualByComparingTo("4500.00");
        assertThat(summary.getTopDebtors()).hasSize(1);

        CustomerAgingDto aging = summary.getTopDebtors().get(0);
        assertThat(aging.getCurrent0To30()).isEqualByComparingTo("1500.00");
        assertThat(aging.getDays31To60()).isEqualByComparingTo("3000.00");
        assertThat(aging.getDays61To90()).isEqualByComparingTo("0.00");
        assertThat(aging.getDaysOver90()).isEqualByComparingTo("0.00");

        // Mathematical reconciliation
        BigDecimal sumBuckets = aging.getCurrent0To30()
                .add(aging.getDays31To60())
                .add(aging.getDays61To90())
                .add(aging.getDaysOver90());
        assertThat(sumBuckets).isEqualByComparingTo(aging.getTotalOutstanding());
    }

    // =========================================================================
    // INVENTORY & VALUATION TESTS
    // =========================================================================

    @Test
    @DisplayName("Inventory: Exact Retail and MRP Valuation labeling and unsupported cost gap")
    void testInventory_ValuationLabeling() {
        when(inventoryRepository.countByTenantId(TENANT_ID)).thenReturn(50L);
        when(inventoryRepository.sumTotalStockUnits(TENANT_ID)).thenReturn(320L);
        when(inventoryRepository.countLowStock(TENANT_ID, 5)).thenReturn(4L);
        when(inventoryRepository.countByTenantIdAndQuantity(TENANT_ID, 0)).thenReturn(2L);
        when(inventoryRepository.calculateTotalStockValuation(TENANT_ID)).thenReturn(new BigDecimal("256000.00"));
        when(inventoryRepository.calculateTotalMrpValuation(TENANT_ID)).thenReturn(new BigDecimal("320000.00"));

        InventorySummaryDto inv = analyticsService.generateInventorySummary(TENANT_ID);

        assertThat(inv.getTotalPhysicalUnits()).isEqualTo(320L);
        assertThat(inv.getRetailValuationSellingPriceBasis()).isEqualByComparingTo("256000.00");
        assertThat(inv.getMrpValuation()).isEqualByComparingTo("320000.00");
        assertThat(inv.getCostValuationStatus()).isEqualTo("UNSUPPORTED_DATA_GAP");
        assertThat(inv.getCostValuationMessage()).contains("Unit cost_price is not tracked");
    }

    // =========================================================================
    // GST ANALYTICS TESTS
    // =========================================================================

    @Test
    @DisplayName("GST Analytics: Respects non-registered tenant configuration")
    void testGstAnalytics_NonRegisteredTenant() {
        ShopGstSettingDto setting = ShopGstSettingDto.builder()
                .isEnabled(false)
                .gstRegistrationType("UNREGISTERED")
                .build();
        when(gstSettingsService.getSettings(TENANT_ID)).thenReturn(setting);

        GstAnalyticsDto gst = analyticsService.generateGstAnalytics(TENANT_ID, null, null);

        assertThat(gst.isGstRegistered()).isFalse();
        assertThat(gst.getTotalOutputTax()).isEqualTo(BigDecimal.ZERO);
        assertThat(gst.getItcNotice()).contains("not GST-registered");
    }

    @Test
    @DisplayName("GST Analytics: Handles GST registered tenant with outward tax and statutory ITC separation")
    void testGstAnalytics_RegisteredTenant() {
        ShopGstSettingDto setting = ShopGstSettingDto.builder()
                .isEnabled(true)
                .gstRegistrationType("REGULAR")
                .gstin("27AABCU9603R1ZM")
                .build();
        when(gstSettingsService.getSettings(TENANT_ID)).thenReturn(setting);

        GstReportSummaryDto sum = GstReportSummaryDto.builder()
                .totalSalesTaxable(new BigDecimal("100000.00"))
                .totalSalesCgst(new BigDecimal("9000.00"))
                .totalSalesSgst(new BigDecimal("9000.00"))
                .totalSalesIgst(BigDecimal.ZERO)
                .totalSalesTax(new BigDecimal("18000.00"))
                .totalCreditNotesTaxable(new BigDecimal("5000.00"))
                .totalCreditNotesTax(new BigDecimal("900.00"))
                .netOutputTaxLiability(new BigDecimal("17100.00"))
                .totalEligibleItc(new BigDecimal("4000.00"))
                .build();
        when(gstReportService.generateSummaryReport(eq(TENANT_ID), any(), any())).thenReturn(sum);

        GstAnalyticsDto gst = analyticsService.generateGstAnalytics(TENANT_ID, null, null);

        assertThat(gst.isGstRegistered()).isTrue();
        assertThat(gst.getTotalTaxableValue()).isEqualByComparingTo("100000.00");
        assertThat(gst.getTotalOutputTax()).isEqualByComparingTo("18000.00");
        assertThat(gst.getNetOutputTaxLiability()).isEqualByComparingTo("17100.00");
        assertThat(gst.getEligibleItc()).isEqualByComparingTo("4000.00");
        assertThat(gst.getItcNotice()).contains("statutory tax claims from purchase invoices");
    }

    // =========================================================================
    // BUSINESS PERFORMANCE SCORE (ELIMINATION OF SYNTHETIC PROTOTYPE)
    // =========================================================================

    @Test
    @DisplayName("Business Performance Score: Disables fake profit/expense scores (scored 0) and uses operational pillars")
    void testBusinessPerformanceScore_ZeroSyntheticProfit() {
        when(scoreRepository.findByTenantIdAndScoreDate(eq(TENANT_ID), any())).thenReturn(Optional.empty());
        when(saleRepository.findByTenantIdOrderByCreatedAtDesc(TENANT_ID)).thenReturn(List.of());
        when(productRepository.countByTenantId(TENANT_ID)).thenReturn(20L);
        when(inventoryRepository.countByTenantId(TENANT_ID)).thenReturn(40L);
        when(inventoryRepository.countLowStock(TENANT_ID, 5)).thenReturn(2L);
        when(inventoryRepository.countByTenantIdAndQuantity(TENANT_ID, 0)).thenReturn(0L);

        when(scoreRepository.save(any(BusinessPerformanceScore.class))).thenAnswer(invocation -> invocation.getArgument(0));

        BusinessPerformanceScoreDto score = scoreService.calculateDailyScore(TENANT_ID);

        assertThat(score.getTotalScore()).isBetween(0, 100);
        // Explicitly check that profit and expense scores are 0 (not fake 15 or 8)
        assertThat(score.getProfitScore()).isEqualTo(0);
        assertThat(score.getExpenseScore()).isEqualTo(0);
        assertThat(score.getMetricsSnapshot()).contains("data_gap_notice");
    }

    // =========================================================================
    // RBAC PERMISSION MASKING TESTS
    // =========================================================================

    @Test
    @DisplayName("RBAC Masking: Staff without canViewSales has revenue masked with [RESTRICTED]")
    void testCategoryReport_StaffMasking() {
        User staffUser = User.builder().id(99L).username("cashier1").roles(Set.of(Role.builder().name("ROLE_STAFF").build())).build();
        UserPrincipal staffPrincipal = UserPrincipal.create(staffUser);

        StaffReportPermission perm = StaffReportPermission.builder()
                .tenantId(TENANT_ID)
                .userId(99L)
                .canViewSales(false)
                .canViewCollections(false)
                .build();
        when(permissionRepository.findByTenantIdAndUserId(TENANT_ID, 99L)).thenReturn(Optional.of(perm));

        SalesOverviewProjection salesProj = mock(SalesOverviewProjection.class);
        when(salesProj.getTotalInvoices()).thenReturn(2L);
        when(salesProj.getGrossBillingAmount()).thenReturn(new BigDecimal("5000.00"));
        when(saleRepository.aggregateSalesOverview(eq(TENANT_ID), any(), any())).thenReturn(salesProj);

        CategoryReportDto dto = analyticsService.generateCategoryReport(TENANT_ID, "SALES", staffPrincipal);

        assertThat(dto.getSummaryMetrics().get("Total Sales Revenue").toString()).contains("[RESTRICTED]");
        assertThat(dto.getSummaryMetrics().get("Total Transactions")).isEqualTo(2L);
    }

    // =========================================================================
    // PHASE 2.1 TARGETED FINANCIAL ACCURACY & LEDGER VERIFICATION TESTS
    // =========================================================================

    @Test
    @DisplayName("Phase 2.1 — Sales Status: Cancelled sales excluded, completed/partially paid/unpaid credit aggregated")
    void testSalesOverview_SalesStatusFilters() {
        // Mock Sales Overview representing repository filter excluding CANCELLED sales
        SalesOverviewProjection salesProj = mock(SalesOverviewProjection.class);
        when(salesProj.getTotalInvoices()).thenReturn(3L); // 1 completed, 1 partially paid, 1 unpaid credit
        when(salesProj.getGrossBillingAmount()).thenReturn(new BigDecimal("15000.00")); // 5000 + 5000 + 5000
        when(salesProj.getTaxableSalesValue()).thenReturn(new BigDecimal("12711.86"));
        when(salesProj.getDiscountTotal()).thenReturn(BigDecimal.ZERO);
        when(salesProj.getOutputTaxTotal()).thenReturn(new BigDecimal("2288.14"));
        when(salesProj.getPaidAmountTotal()).thenReturn(new BigDecimal("7000.00")); // 5000 (completed) + 2000 (partial) + 0 (unpaid)
        when(salesProj.getDueAmountTotal()).thenReturn(new BigDecimal("8000.00"));  // 0 + 3000 (partial) + 5000 (unpaid)

        when(saleRepository.aggregateSalesOverview(eq(TENANT_ID), any(), any())).thenReturn(salesProj);
        when(returnRepository.aggregateReturnSummary(eq(TENANT_ID), any(), any())).thenReturn(null);

        SalesOverviewDto dto = analyticsService.generateSalesOverview(TENANT_ID, null, null);

        assertThat(dto.getTotalInvoices()).isEqualTo(3L);
        assertThat(dto.getGrossBillingAmount()).isEqualByComparingTo("15000.00");
        assertThat(dto.getActualCollections()).isEqualByComparingTo("7000.00");
        assertThat(dto.getOutstandingDueAmount()).isEqualByComparingTo("8000.00");
        assertThat(dto.getNetBillingValue()).isEqualByComparingTo("15000.00");
        assertThat(dto.getNetBillingSemantics()).isEqualTo("TRANSACTION_PERIOD_NET_BILLING_ACTIVITY");
    }

    @Test
    @DisplayName("Phase 2.1 — Sales Overview: Refunded and Partially Refunded sales in Net Billing")
    void testSalesOverview_RefundedAndPartiallyRefundedSales() {
        SalesOverviewProjection salesProj = mock(SalesOverviewProjection.class);
        when(salesProj.getTotalInvoices()).thenReturn(2L);
        when(salesProj.getGrossBillingAmount()).thenReturn(new BigDecimal("10000.00")); // 1 fully refunded sale (4000) + 1 partially refunded sale (6000)
        when(salesProj.getPaidAmountTotal()).thenReturn(new BigDecimal("10000.00"));

        ReturnSummaryProjection returnProj = mock(ReturnSummaryProjection.class);
        when(returnProj.getTotalReturnAmount()).thenReturn(new BigDecimal("6000.00")); // 4000 full + 2000 partial
        when(returnProj.getNetRefundAmount()).thenReturn(new BigDecimal("6000.00"));   // actual refund disbursed
        when(returnProj.getAdditionalPaymentAmount()).thenReturn(BigDecimal.ZERO);

        when(saleRepository.aggregateSalesOverview(eq(TENANT_ID), any(), any())).thenReturn(salesProj);
        when(returnRepository.aggregateReturnSummary(eq(TENANT_ID), any(), any())).thenReturn(returnProj);

        SalesOverviewDto dto = analyticsService.generateSalesOverview(TENANT_ID, null, null);

        assertThat(dto.getGrossBillingAmount()).isEqualByComparingTo("10000.00");
        assertThat(dto.getTotalRefunds()).isEqualByComparingTo("6000.00");
        // Net Billing Activity = 10000 - 6000 = 4000.00
        assertThat(dto.getNetBillingValue()).isEqualByComparingTo("4000.00");
    }

    @Test
    @DisplayName("Phase 2.1 — Udhari FIFO: Chronological interleaved debits and credits")
    void testCustomerUdhari_InterleavedDebitsAndCreditsChronologicalOrder() {
        Customer customer = Customer.builder()
                .id(2L)
                .tenantId(TENANT_ID)
                .name("Sunita Sharma")
                .phone("9123456789")
                .creditLimit(new BigDecimal("20000.00"))
                .currentBalance(new BigDecimal("500.00"))
                .build();

        when(customerRepository.countCustomersWithOutstandingBalance(TENANT_ID)).thenReturn(1L);
        when(customerRepository.getTotalOutstandingBalance(TENANT_ID)).thenReturn(new BigDecimal("500.00"));
        when(customerRepository.getTotalCreditLimitForDebtors(TENANT_ID)).thenReturn(new BigDecimal("20000.00"));
        when(customerRepository.findByTenantIdAndCurrentBalanceGreaterThanOrderByCurrentBalanceDesc(eq(TENANT_ID), eq(BigDecimal.ZERO)))
                .thenReturn(List.of(customer));

        // Debit 1: Day 100, 1000.00
        // Credit 1: Day 50, 1000.00 (settles Debit 1)
        // Debit 2: Day 20, 500.00 (remains open, age 20 days -> 0-30 bucket)
        Instant d100 = NOW.minus(100, ChronoUnit.DAYS);
        Instant d50 = NOW.minus(50, ChronoUnit.DAYS);
        Instant d20 = NOW.minus(20, ChronoUnit.DAYS);

        CustomerLedgerEntry debit1 = CustomerLedgerEntry.builder().entryType("DEBIT").amount(new BigDecimal("1000.00")).createdAt(d100).build();
        CustomerLedgerEntry credit1 = CustomerLedgerEntry.builder().entryType("CREDIT").amount(new BigDecimal("1000.00")).createdAt(d50).build();
        CustomerLedgerEntry debit2 = CustomerLedgerEntry.builder().entryType("DEBIT").amount(new BigDecimal("500.00")).createdAt(d20).build();

        when(customerLedgerEntryRepository.findByTenantIdAndCustomerIdOrderByCreatedAtAsc(TENANT_ID, 2L))
                .thenReturn(List.of(debit1, credit1, debit2));

        CustomerUdhariSummaryDto summary = analyticsService.generateCustomerUdhariSummary(TENANT_ID);

        CustomerAgingDto aging = summary.getTopDebtors().get(0);
        assertThat(aging.getCurrent0To30()).isEqualByComparingTo("500.00");
        assertThat(aging.getDays31To60()).isEqualByComparingTo("0.00");
        assertThat(aging.getDays61To90()).isEqualByComparingTo("0.00");
        assertThat(aging.getDaysOver90()).isEqualByComparingTo("0.00");
        assertThat(aging.getUnallocatedBalance()).isEqualByComparingTo("0.00");
        assertThat(aging.getLastPaymentDate()).isEqualTo(d50);
        assertThat(aging.getOldestUnpaidDate()).isEqualTo(d20);
    }

    @Test
    @DisplayName("Phase 2.1 — Udhari FIFO: Advance credit prior to debit")
    void testCustomerUdhari_AdvanceCreditPriorToDebit() {
        Customer customer = Customer.builder()
                .id(3L)
                .tenantId(TENANT_ID)
                .name("Anil Verma")
                .phone("9988776655")
                .creditLimit(new BigDecimal("10000.00"))
                .currentBalance(new BigDecimal("600.00"))
                .build();

        when(customerRepository.countCustomersWithOutstandingBalance(TENANT_ID)).thenReturn(1L);
        when(customerRepository.getTotalOutstandingBalance(TENANT_ID)).thenReturn(new BigDecimal("600.00"));
        when(customerRepository.getTotalCreditLimitForDebtors(TENANT_ID)).thenReturn(new BigDecimal("10000.00"));
        when(customerRepository.findByTenantIdAndCurrentBalanceGreaterThanOrderByCurrentBalanceDesc(eq(TENANT_ID), eq(BigDecimal.ZERO)))
                .thenReturn(List.of(customer));

        // Credit 1 (Advance payment): Day 60, 400.00
        // Debit 1: Day 10, 1000.00 (offset by 400 advance -> 600 remains unpaid at Day 10)
        Instant d60 = NOW.minus(60, ChronoUnit.DAYS);
        Instant d10 = NOW.minus(10, ChronoUnit.DAYS);

        CustomerLedgerEntry credit1 = CustomerLedgerEntry.builder().entryType("CREDIT").amount(new BigDecimal("400.00")).createdAt(d60).build();
        CustomerLedgerEntry debit1 = CustomerLedgerEntry.builder().entryType("DEBIT").amount(new BigDecimal("1000.00")).createdAt(d10).build();

        when(customerLedgerEntryRepository.findByTenantIdAndCustomerIdOrderByCreatedAtAsc(TENANT_ID, 3L))
                .thenReturn(List.of(credit1, debit1));

        CustomerUdhariSummaryDto summary = analyticsService.generateCustomerUdhariSummary(TENANT_ID);

        CustomerAgingDto aging = summary.getTopDebtors().get(0);
        assertThat(aging.getCurrent0To30()).isEqualByComparingTo("600.00");
        assertThat(aging.getDays31To60()).isEqualByComparingTo("0.00");
        assertThat(aging.getDays61To90()).isEqualByComparingTo("0.00");
        assertThat(aging.getDaysOver90()).isEqualByComparingTo("0.00");
        assertThat(aging.getUnallocatedBalance()).isEqualByComparingTo("0.00");
        assertThat(aging.getOldestUnpaidDate()).isEqualTo(d10);
    }

    @Test
    @DisplayName("Phase 2.1 — Udhari FIFO: Unallocated balance residual explicitly reported and not dumped into 0-30 days")
    void testCustomerUdhari_UnallocatedBalanceResidualNotAssumedCurrent0To30() {
        Customer customer = Customer.builder()
                .id(4L)
                .tenantId(TENANT_ID)
                .name("Kavita Patel")
                .phone("9811223344")
                .creditLimit(new BigDecimal("15000.00"))
                .currentBalance(new BigDecimal("5000.00")) // Ledger only accounts for 2000, 3000 is unallocated opening balance
                .build();

        when(customerRepository.countCustomersWithOutstandingBalance(TENANT_ID)).thenReturn(1L);
        when(customerRepository.getTotalOutstandingBalance(TENANT_ID)).thenReturn(new BigDecimal("5000.00"));
        when(customerRepository.getTotalCreditLimitForDebtors(TENANT_ID)).thenReturn(new BigDecimal("15000.00"));
        when(customerRepository.findByTenantIdAndCurrentBalanceGreaterThanOrderByCurrentBalanceDesc(eq(TENANT_ID), eq(BigDecimal.ZERO)))
                .thenReturn(List.of(customer));

        Instant d40 = NOW.minus(40, ChronoUnit.DAYS);
        CustomerLedgerEntry debit1 = CustomerLedgerEntry.builder().entryType("DEBIT").amount(new BigDecimal("2000.00")).createdAt(d40).build();

        when(customerLedgerEntryRepository.findByTenantIdAndCustomerIdOrderByCreatedAtAsc(TENANT_ID, 4L))
                .thenReturn(List.of(debit1));

        CustomerUdhariSummaryDto summary = analyticsService.generateCustomerUdhariSummary(TENANT_ID);

        CustomerAgingDto aging = summary.getTopDebtors().get(0);
        assertThat(aging.getCurrent0To30()).isEqualByComparingTo("0.00");
        assertThat(aging.getDays31To60()).isEqualByComparingTo("2000.00");
        assertThat(aging.getDays61To90()).isEqualByComparingTo("0.00");
        assertThat(aging.getDaysOver90()).isEqualByComparingTo("0.00");
        // Crucial: 3000 residual MUST be in unallocatedBalance, NOT current0To30!
        assertThat(aging.getUnallocatedBalance()).isEqualByComparingTo("3000.00");
        assertThat(summary.getAgingUnallocatedBalance()).isEqualByComparingTo("3000.00");

        BigDecimal totalSum = aging.getCurrent0To30()
                .add(aging.getDays31To60())
                .add(aging.getDays61To90())
                .add(aging.getDaysOver90())
                .add(aging.getUnallocatedBalance());
        assertThat(totalSum).isEqualByComparingTo("5000.00");
    }

    @Test
    @DisplayName("Phase 2.1 — Register EOD: Recorded return amount vs disbursed cash refund distinction")
    void testRegisterEod_RecordedReturnVsDisbursedCashRefund() {
        ReturnSummaryProjection returnProj = mock(ReturnSummaryProjection.class);
        when(returnProj.getTotalReturnAmount()).thenReturn(new BigDecimal("4500.00")); // Recorded merchandise value returned
        when(returnProj.getNetRefundAmount()).thenReturn(new BigDecimal("1500.00"));   // Net cash/UPI refund disbursed
        when(returnProj.getAdditionalPaymentAmount()).thenReturn(new BigDecimal("500.00"));

        when(returnRepository.aggregateReturnSummary(eq(TENANT_ID), any(), any())).thenReturn(returnProj);
        when(returnRepository.sumRefundsByMethod(eq(TENANT_ID), eq("CASH"), any(), any())).thenReturn(new BigDecimal("1500.00"));
        when(returnRepository.sumRefundsByMethod(eq(TENANT_ID), eq("UPI"), any(), any())).thenReturn(BigDecimal.ZERO);
        when(returnRepository.sumExchangeAdditionsByMethod(eq(TENANT_ID), eq("CASH"), any(), any())).thenReturn(new BigDecimal("500.00"));
        when(returnRepository.sumExchangeAdditionsByMethod(eq(TENANT_ID), eq("UPI"), any(), any())).thenReturn(BigDecimal.ZERO);

        RegisterEodDto eod = analyticsService.generateRegisterEod(TENANT_ID, null, null, null);

        assertThat(eod.getTotalRecordedReturnAmount()).isEqualByComparingTo("4500.00");
        assertThat(eod.getTotalRefundsDisbursed()).isEqualByComparingTo("1500.00");
        assertThat(eod.getTotalCashRefundsDisbursed()).isEqualByComparingTo("1500.00");
        assertThat(eod.getTotalExchangeAdditionalCollected()).isEqualByComparingTo("500.00");
    }

    // =========================================================================
    // PHASE 2.1.1 — TARGETED EDGE-CASE VERIFICATION TESTS
    // =========================================================================

    @Test
    @DisplayName("Phase 2.1.1 — Register EOD: Drawer balance semantics, deprecation alias, and explicit tracking notice")
    void testRegisterEod_DrawerSemanticsAndDeprecationNotice() {
        PaymentMethodSummaryProjection posCash = mock(PaymentMethodSummaryProjection.class);
        when(posCash.getPaymentMethod()).thenReturn("CASH");
        when(posCash.getTotalAmount()).thenReturn(new BigDecimal("5000.00"));
        when(posCash.getPaymentCount()).thenReturn(5L);

        PaymentMethodSummaryProjection udhariCash = mock(PaymentMethodSummaryProjection.class);
        when(udhariCash.getPaymentMethod()).thenReturn("CASH");
        when(udhariCash.getTotalAmount()).thenReturn(new BigDecimal("1500.00"));
        when(udhariCash.getPaymentCount()).thenReturn(2L);

        when(salePaymentRepository.aggregateSalePaymentsByMethod(eq(TENANT_ID), any(), any()))
                .thenReturn(List.of(posCash));
        when(customerPaymentRepository.aggregateCustomerPaymentsByMethod(eq(TENANT_ID), any(), any()))
                .thenReturn(List.of(udhariCash));

        when(returnRepository.sumRefundsByMethod(eq(TENANT_ID), eq("CASH"), any(), any()))
                .thenReturn(new BigDecimal("600.00"));
        when(returnRepository.sumRefundsByMethod(eq(TENANT_ID), eq("UPI"), any(), any()))
                .thenReturn(BigDecimal.ZERO);
        when(returnRepository.sumExchangeAdditionsByMethod(eq(TENANT_ID), eq("CASH"), any(), any()))
                .thenReturn(new BigDecimal("300.00"));
        when(returnRepository.sumExchangeAdditionsByMethod(eq(TENANT_ID), eq("UPI"), any(), any()))
                .thenReturn(BigDecimal.ZERO);

        RegisterEodDto eod = analyticsService.generateRegisterEod(TENANT_ID, null, null, null);

        // Net recorded cash movement: 5000 (POS) + 1500 (Udhari) + 300 (Exchange) - 600 (Refund) = 6200.00
        assertThat(eod.getNetRecordedCashMovement()).isEqualByComparingTo("6200.00");
        // Deprecated alias must return identical value for backward compatibility
        assertThat(eod.getNetCashInDrawer()).isEqualByComparingTo("6200.00");
        // Status and notice verification
        assertThat(eod.getCashDrawerTrackingStatus()).isEqualTo("RECORDED_MOVEMENTS_ONLY");
        assertThat(eod.getCashDrawerNotice())
                .contains("opening cash float")
                .contains("owner withdrawals");

        // TenderCollectionSummary verification
        RegisterEodDto.TenderCollectionSummary cashSummary = eod.getTenders().stream()
                .filter(t -> "CASH".equalsIgnoreCase(t.getPaymentMethod()))
                .findFirst()
                .orElse(null);
        assertThat(cashSummary).isNotNull();
        assertThat(cashSummary.getNetRecordedMovement()).isEqualByComparingTo("6200.00");
        assertThat(cashSummary.getNetAmount()).isEqualByComparingTo("6200.00");
    }

    @Test
    @DisplayName("Phase 4.6.2 — Register EOD: Multi-cashier staff data-isolation and ownership verification")
    void testRegisterEod_MultiCashierDataIsolation() {
        // Define Staff Cashier A (id=101, username="cashier_a")
        UserPrincipal cashierA = new UserPrincipal(
                101L, TENANT_ID, "cashier_a", "cashier_a@test.com", "pass", true, true,
                java.util.Set.of(new SimpleGrantedAuthority("ROLE_STAFF"))
        );

        // Define Staff Cashier B (id=102, username="cashier_b")
        UserPrincipal cashierB = new UserPrincipal(
                102L, TENANT_ID, "cashier_b", "cashier_b@test.com", "pass", true, true,
                java.util.Set.of(new SimpleGrantedAuthority("ROLE_STAFF"))
        );

        // Define Shop Owner (id=1, username="owner")
        UserPrincipal shopOwner = new UserPrincipal(
                1L, TENANT_ID, "owner", "owner@test.com", "pass", true, true,
                java.util.Set.of(new SimpleGrantedAuthority("ROLE_SHOP_OWNER"))
        );

        // Define Head Cashier with can_view_collections = true
        UserPrincipal headCashier = new UserPrincipal(
                103L, TENANT_ID, "head_cashier", "head@test.com", "pass", true, true,
                java.util.Set.of(new SimpleGrantedAuthority("ROLE_STAFF"))
        );

        // Permissions: Cashier A & B have can_view_collections = false; Head Cashier has true
        when(permissionRepository.findByTenantIdAndUserId(eq(TENANT_ID), eq(101L)))
                .thenReturn(java.util.Optional.of(StaffReportPermission.builder().tenantId(TENANT_ID).userId(101L).canViewCollections(false).build()));
        when(permissionRepository.findByTenantIdAndUserId(eq(TENANT_ID), eq(102L)))
                .thenReturn(java.util.Optional.of(StaffReportPermission.builder().tenantId(TENANT_ID).userId(102L).canViewCollections(false).build()));
        when(permissionRepository.findByTenantIdAndUserId(eq(TENANT_ID), eq(103L)))
                .thenReturn(java.util.Optional.of(StaffReportPermission.builder().tenantId(TENANT_ID).userId(103L).canViewCollections(true).build()));

        // --- Mock Data for Cashier A ---
        PaymentMethodSummaryProjection posCashA = mock(PaymentMethodSummaryProjection.class);
        when(posCashA.getPaymentMethod()).thenReturn("CASH");
        when(posCashA.getTotalAmount()).thenReturn(new BigDecimal("3000.00"));
        when(posCashA.getPaymentCount()).thenReturn(3L);

        PaymentMethodSummaryProjection posUpiA = mock(PaymentMethodSummaryProjection.class);
        when(posUpiA.getPaymentMethod()).thenReturn("UPI");
        when(posUpiA.getTotalAmount()).thenReturn(new BigDecimal("2000.00"));
        when(posUpiA.getPaymentCount()).thenReturn(2L);

        when(salePaymentRepository.aggregateSalePaymentsByMethodAndSalesperson(eq(TENANT_ID), eq(101L), any(), any()))
                .thenReturn(List.of(posCashA, posUpiA));

        PaymentMethodSummaryProjection udhariCashA = mock(PaymentMethodSummaryProjection.class);
        when(udhariCashA.getPaymentMethod()).thenReturn("CASH");
        when(udhariCashA.getTotalAmount()).thenReturn(new BigDecimal("1000.00"));
        when(udhariCashA.getPaymentCount()).thenReturn(1L);

        PaymentMethodSummaryProjection udhariUpiA = mock(PaymentMethodSummaryProjection.class);
        when(udhariUpiA.getPaymentMethod()).thenReturn("UPI");
        when(udhariUpiA.getTotalAmount()).thenReturn(new BigDecimal("500.00"));
        when(udhariUpiA.getPaymentCount()).thenReturn(1L);

        when(customerPaymentRepository.aggregateCustomerPaymentsByMethodAndStaff(eq(TENANT_ID), eq("cashier_a"), any(), any()))
                .thenReturn(List.of(udhariCashA, udhariUpiA));

        ReturnSummaryProjection retProjA = mock(ReturnSummaryProjection.class);
        when(retProjA.getTotalReturnAmount()).thenReturn(new BigDecimal("1500.00"));
        when(retProjA.getNetRefundAmount()).thenReturn(new BigDecimal("500.00"));
        when(retProjA.getAdditionalPaymentAmount()).thenReturn(new BigDecimal("150.00"));

        when(returnRepository.aggregateReturnSummaryByProcessedBy(eq(TENANT_ID), eq(101L), any(), any()))
                .thenReturn(retProjA);
        when(returnRepository.sumRefundsByMethodAndProcessedBy(eq(TENANT_ID), eq("CASH"), eq(101L), any(), any()))
                .thenReturn(new BigDecimal("300.00"));
        when(returnRepository.sumRefundsByMethodAndProcessedBy(eq(TENANT_ID), eq("UPI"), eq(101L), any(), any()))
                .thenReturn(new BigDecimal("200.00"));
        when(returnRepository.sumExchangeAdditionsByMethodAndProcessedBy(eq(TENANT_ID), eq("CASH"), eq(101L), any(), any()))
                .thenReturn(new BigDecimal("100.00"));
        when(returnRepository.sumExchangeAdditionsByMethodAndProcessedBy(eq(TENANT_ID), eq("UPI"), eq(101L), any(), any()))
                .thenReturn(new BigDecimal("50.00"));

        // --- Mock Data for Cashier B ---
        PaymentMethodSummaryProjection posCashB = mock(PaymentMethodSummaryProjection.class);
        when(posCashB.getPaymentMethod()).thenReturn("CASH");
        when(posCashB.getTotalAmount()).thenReturn(new BigDecimal("7000.00"));
        when(posCashB.getPaymentCount()).thenReturn(5L);

        PaymentMethodSummaryProjection posUpiB = mock(PaymentMethodSummaryProjection.class);
        when(posUpiB.getPaymentMethod()).thenReturn("UPI");
        when(posUpiB.getTotalAmount()).thenReturn(new BigDecimal("5000.00"));
        when(posUpiB.getPaymentCount()).thenReturn(4L);

        when(salePaymentRepository.aggregateSalePaymentsByMethodAndSalesperson(eq(TENANT_ID), eq(102L), any(), any()))
                .thenReturn(List.of(posCashB, posUpiB));

        PaymentMethodSummaryProjection udhariCashB = mock(PaymentMethodSummaryProjection.class);
        when(udhariCashB.getPaymentMethod()).thenReturn("CASH");
        when(udhariCashB.getTotalAmount()).thenReturn(new BigDecimal("2000.00"));
        when(udhariCashB.getPaymentCount()).thenReturn(2L);

        PaymentMethodSummaryProjection udhariUpiB = mock(PaymentMethodSummaryProjection.class);
        when(udhariUpiB.getPaymentMethod()).thenReturn("UPI");
        when(udhariUpiB.getTotalAmount()).thenReturn(new BigDecimal("1000.00"));
        when(udhariUpiB.getPaymentCount()).thenReturn(2L);

        when(customerPaymentRepository.aggregateCustomerPaymentsByMethodAndStaff(eq(TENANT_ID), eq("cashier_b"), any(), any()))
                .thenReturn(List.of(udhariCashB, udhariUpiB));

        ReturnSummaryProjection retProjB = mock(ReturnSummaryProjection.class);
        when(retProjB.getTotalReturnAmount()).thenReturn(new BigDecimal("3000.00"));
        when(retProjB.getNetRefundAmount()).thenReturn(new BigDecimal("1200.00"));
        when(retProjB.getAdditionalPaymentAmount()).thenReturn(new BigDecimal("300.00"));

        when(returnRepository.aggregateReturnSummaryByProcessedBy(eq(TENANT_ID), eq(102L), any(), any()))
                .thenReturn(retProjB);
        when(returnRepository.sumRefundsByMethodAndProcessedBy(eq(TENANT_ID), eq("CASH"), eq(102L), any(), any()))
                .thenReturn(new BigDecimal("800.00"));
        when(returnRepository.sumRefundsByMethodAndProcessedBy(eq(TENANT_ID), eq("UPI"), eq(102L), any(), any()))
                .thenReturn(new BigDecimal("400.00"));
        when(returnRepository.sumExchangeAdditionsByMethodAndProcessedBy(eq(TENANT_ID), eq("CASH"), eq(102L), any(), any()))
                .thenReturn(new BigDecimal("200.00"));
        when(returnRepository.sumExchangeAdditionsByMethodAndProcessedBy(eq(TENANT_ID), eq("UPI"), eq(102L), any(), any()))
                .thenReturn(new BigDecimal("100.00"));

        // --- Mock Tenant-Wide Totals (A + B) ---
        PaymentMethodSummaryProjection posCashAll = mock(PaymentMethodSummaryProjection.class);
        when(posCashAll.getPaymentMethod()).thenReturn("CASH");
        when(posCashAll.getTotalAmount()).thenReturn(new BigDecimal("10000.00"));
        when(posCashAll.getPaymentCount()).thenReturn(8L);

        PaymentMethodSummaryProjection posUpiAll = mock(PaymentMethodSummaryProjection.class);
        when(posUpiAll.getPaymentMethod()).thenReturn("UPI");
        when(posUpiAll.getTotalAmount()).thenReturn(new BigDecimal("7000.00"));
        when(posUpiAll.getPaymentCount()).thenReturn(6L);

        when(salePaymentRepository.aggregateSalePaymentsByMethod(eq(TENANT_ID), any(), any()))
                .thenReturn(List.of(posCashAll, posUpiAll));

        PaymentMethodSummaryProjection udhariCashAll = mock(PaymentMethodSummaryProjection.class);
        when(udhariCashAll.getPaymentMethod()).thenReturn("CASH");
        when(udhariCashAll.getTotalAmount()).thenReturn(new BigDecimal("3000.00"));
        when(udhariCashAll.getPaymentCount()).thenReturn(3L);

        PaymentMethodSummaryProjection udhariUpiAll = mock(PaymentMethodSummaryProjection.class);
        when(udhariUpiAll.getPaymentMethod()).thenReturn("UPI");
        when(udhariUpiAll.getTotalAmount()).thenReturn(new BigDecimal("1500.00"));
        when(udhariUpiAll.getPaymentCount()).thenReturn(3L);

        when(customerPaymentRepository.aggregateCustomerPaymentsByMethod(eq(TENANT_ID), any(), any()))
                .thenReturn(List.of(udhariCashAll, udhariUpiAll));

        ReturnSummaryProjection retProjAll = mock(ReturnSummaryProjection.class);
        when(retProjAll.getTotalReturnAmount()).thenReturn(new BigDecimal("4500.00"));
        when(retProjAll.getNetRefundAmount()).thenReturn(new BigDecimal("1700.00"));
        when(retProjAll.getAdditionalPaymentAmount()).thenReturn(new BigDecimal("450.00"));

        when(returnRepository.aggregateReturnSummary(eq(TENANT_ID), any(), any()))
                .thenReturn(retProjAll);
        when(returnRepository.sumRefundsByMethod(eq(TENANT_ID), eq("CASH"), any(), any()))
                .thenReturn(new BigDecimal("1100.00"));
        when(returnRepository.sumRefundsByMethod(eq(TENANT_ID), eq("UPI"), any(), any()))
                .thenReturn(new BigDecimal("600.00"));
        when(returnRepository.sumExchangeAdditionsByMethod(eq(TENANT_ID), eq("CASH"), any(), any()))
                .thenReturn(new BigDecimal("300.00"));
        when(returnRepository.sumExchangeAdditionsByMethod(eq(TENANT_ID), eq("UPI"), any(), any()))
                .thenReturn(new BigDecimal("150.00"));

        // =====================================================================
        // EXECUTION & ASSERTIONS
        // =====================================================================

        // 1. CASHIER A (can_view_collections = false)
        RegisterEodDto eodA = analyticsService.generateRegisterEod(TENANT_ID, null, null, cashierA);
        assertThat(eodA.getCashierStaffName()).isEqualTo("cashier_a");
        assertThat(eodA.getTotalPosCollections()).isEqualByComparingTo("5000.00");
        assertThat(eodA.getTotalUdhariSettlements()).isEqualByComparingTo("1500.00");
        assertThat(eodA.getTotalExchangeAdditionalCollected()).isEqualByComparingTo("150.00");
        assertThat(eodA.getTotalRefundsDisbursed()).isEqualByComparingTo("500.00");
        assertThat(eodA.getTotalCashRefundsDisbursed()).isEqualByComparingTo("300.00");
        assertThat(eodA.getTotalUpiRefundsDisbursed()).isEqualByComparingTo("200.00");
        assertThat(eodA.getTotalRecordedReturnAmount()).isEqualByComparingTo("1500.00");
        // Net Cash: 3000 (POS) + 1000 (Udhari) + 100 (Exchange) - 300 (Refund) = 3800.00
        assertThat(eodA.getNetRecordedCashMovement()).isEqualByComparingTo("3800.00");
        // Net UPI: 2000 (POS) + 500 (Udhari) + 50 (Exchange) - 200 (Refund) = 2350.00
        assertThat(eodA.getNetUpiSettlement()).isEqualByComparingTo("2350.00");
        // Net Total: 3800 + 2350 = 6150.00
        assertThat(eodA.getNetTotalCollections()).isEqualByComparingTo("6150.00");
        assertThat(eodA.getTotalGrossInflow()).isEqualByComparingTo("6650.00");

        // 2. CASHIER B (can_view_collections = false)
        RegisterEodDto eodB = analyticsService.generateRegisterEod(TENANT_ID, null, null, cashierB);
        assertThat(eodB.getCashierStaffName()).isEqualTo("cashier_b");
        assertThat(eodB.getTotalPosCollections()).isEqualByComparingTo("12000.00");
        assertThat(eodB.getTotalUdhariSettlements()).isEqualByComparingTo("3000.00");
        assertThat(eodB.getTotalExchangeAdditionalCollected()).isEqualByComparingTo("300.00");
        assertThat(eodB.getTotalRefundsDisbursed()).isEqualByComparingTo("1200.00");
        assertThat(eodB.getTotalCashRefundsDisbursed()).isEqualByComparingTo("800.00");
        assertThat(eodB.getTotalUpiRefundsDisbursed()).isEqualByComparingTo("400.00");
        assertThat(eodB.getTotalRecordedReturnAmount()).isEqualByComparingTo("3000.00");
        // Net Cash: 7000 (POS) + 2000 (Udhari) + 200 (Exchange) - 800 (Refund) = 8400.00
        assertThat(eodB.getNetRecordedCashMovement()).isEqualByComparingTo("8400.00");
        // Net UPI: 5000 (POS) + 1000 (Udhari) + 100 (Exchange) - 400 (Refund) = 5700.00
        assertThat(eodB.getNetUpiSettlement()).isEqualByComparingTo("5700.00");
        // Net Total: 8400 + 5700 = 14100.00
        assertThat(eodB.getNetTotalCollections()).isEqualByComparingTo("14100.00");
        assertThat(eodB.getTotalGrossInflow()).isEqualByComparingTo("15300.00");

        // 3. CROSS-CASHIER ISOLATION VERIFICATION
        assertThat(eodA.getTotalPosCollections()).isNotEqualTo(eodB.getTotalPosCollections());
        assertThat(eodA.getNetRecordedCashMovement()).isNotEqualTo(eodB.getNetRecordedCashMovement());
        assertThat(eodA.getTotalRecordedReturnAmount()).isNotEqualTo(eodB.getTotalRecordedReturnAmount());

        // 4. SHOP OWNER (Full shop-wide totals)
        RegisterEodDto eodOwner = analyticsService.generateRegisterEod(TENANT_ID, null, null, shopOwner);
        assertThat(eodOwner.getCashierStaffName()).isNull();
        assertThat(eodOwner.getTotalPosCollections()).isEqualByComparingTo("17000.00");
        assertThat(eodOwner.getTotalUdhariSettlements()).isEqualByComparingTo("4500.00");
        assertThat(eodOwner.getTotalExchangeAdditionalCollected()).isEqualByComparingTo("450.00");
        assertThat(eodOwner.getTotalRefundsDisbursed()).isEqualByComparingTo("1700.00");
        assertThat(eodOwner.getTotalCashRefundsDisbursed()).isEqualByComparingTo("1100.00");
        assertThat(eodOwner.getTotalUpiRefundsDisbursed()).isEqualByComparingTo("600.00");
        assertThat(eodOwner.getTotalRecordedReturnAmount()).isEqualByComparingTo("4500.00");
        assertThat(eodOwner.getTotalGrossInflow()).isEqualByComparingTo("21950.00");

        // 5. STAFF WITH can_view_collections = true (Preserves permitted shop-wide view)
        RegisterEodDto eodHead = analyticsService.generateRegisterEod(TENANT_ID, null, null, headCashier);
        assertThat(eodHead.getCashierStaffName()).isNull();
        assertThat(eodHead.getTotalPosCollections()).isEqualByComparingTo("17000.00");
        assertThat(eodHead.getTotalRefundsDisbursed()).isEqualByComparingTo("1700.00");
    }

    @Test
    @DisplayName("Phase 2.1.1 — Customer Udhari: Same-timestamp deterministic tie-breaking (createdAt -> id -> DEBIT before CREDIT)")
    void testCustomerUdhari_SameTimestampDeterministicTieBreaking() {
        Customer customer = Customer.builder()
                .id(10L)
                .tenantId(TENANT_ID)
                .name("Vikram Singh")
                .phone("9876543222")
                .creditLimit(new BigDecimal("20000.00"))
                .currentBalance(new BigDecimal("2500.00"))
                .build();

        when(customerRepository.countCustomersWithOutstandingBalance(TENANT_ID)).thenReturn(1L);
        when(customerRepository.getTotalOutstandingBalance(TENANT_ID)).thenReturn(new BigDecimal("2500.00"));
        when(customerRepository.getTotalCreditLimitForDebtors(TENANT_ID)).thenReturn(new BigDecimal("20000.00"));
        when(customerRepository.findByTenantIdAndCurrentBalanceGreaterThanOrderByCurrentBalanceDesc(eq(TENANT_ID), eq(BigDecimal.ZERO)))
                .thenReturn(List.of(customer));

        Instant exactSameInstant = NOW.minus(20, ChronoUnit.DAYS);

        // Entries occurring at exact same millisecond:
        // entryA: DEBIT 2500, id=2
        // entryB: DEBIT 1000, id=1
        // entryC: CREDIT 1000, id=3
        // Sorted order must be:
        // 1. entryB (id=1, DEBIT 1000)
        // 2. entryA (id=2, DEBIT 2500)
        // 3. entryC (id=3, CREDIT 1000)
        // FIFO credit 1000 settles entryB (1000) completely.
        // Remaining unpaid debit is entryA (2500.00, age 20 days -> current0To30).
        CustomerLedgerEntry entryA = CustomerLedgerEntry.builder().id(2L).entryType("DEBIT").amount(new BigDecimal("2500.00")).createdAt(exactSameInstant).build();
        CustomerLedgerEntry entryB = CustomerLedgerEntry.builder().id(1L).entryType("DEBIT").amount(new BigDecimal("1000.00")).createdAt(exactSameInstant).build();
        CustomerLedgerEntry entryC = CustomerLedgerEntry.builder().id(3L).entryType("CREDIT").amount(new BigDecimal("1000.00")).createdAt(exactSameInstant).build();

        // Pass out of order in mock
        when(customerLedgerEntryRepository.findByTenantIdAndCustomerIdOrderByCreatedAtAscIdAsc(TENANT_ID, 10L))
                .thenReturn(List.of(entryC, entryA, entryB));

        CustomerUdhariSummaryDto summary = analyticsService.generateCustomerUdhariSummary(TENANT_ID);

        CustomerAgingDto aging = summary.getTopDebtors().get(0);
        assertThat(aging.getCurrent0To30()).isEqualByComparingTo("2500.00");
        assertThat(aging.getDays31To60()).isEqualByComparingTo("0.00");
        assertThat(aging.getDays61To90()).isEqualByComparingTo("0.00");
        assertThat(aging.getDaysOver90()).isEqualByComparingTo("0.00");
        assertThat(aging.getUnallocatedBalance()).isEqualByComparingTo("0.00");
        assertThat(aging.getReconciliationDiscrepancy()).isEqualByComparingTo("0.00");
    }

    @Test
    @DisplayName("Phase 2.1.2 — Customer Udhari: Bidirectional balance reconciliation when balance < ledgerDebitTotal")
    void testCustomerUdhari_BalanceLessThanLedgerDebitTotal_NegativeDiscrepancy() {
        Customer customer = Customer.builder()
                .id(20L)
                .tenantId(TENANT_ID)
                .name("Anil Verma")
                .phone("9876543333")
                .creditLimit(new BigDecimal("15000.00"))
                .currentBalance(new BigDecimal("1500.00")) // Customer master says 1500
                .build();

        when(customerRepository.countCustomersWithOutstandingBalance(TENANT_ID)).thenReturn(1L);
        when(customerRepository.getTotalOutstandingBalance(TENANT_ID)).thenReturn(new BigDecimal("1500.00"));
        when(customerRepository.getTotalCreditLimitForDebtors(TENANT_ID)).thenReturn(new BigDecimal("15000.00"));
        when(customerRepository.findByTenantIdAndCurrentBalanceGreaterThanOrderByCurrentBalanceDesc(eq(TENANT_ID), eq(BigDecimal.ZERO)))
                .thenReturn(List.of(customer));

        // Ledger has 2 debits totaling 3000.00, but 0 credits:
        // Debit 1: 45 days ago, 2000.00 (31-60 days)
        // Debit 2: 10 days ago, 1000.00 (0-30 days)
        // Total debit = 3000.00. But customer balance is only 1500.00!
        // We do NOT trim/fabricate bucket reductions.
        // days31To60 = 2000.00, current0To30 = 1000.00
        // reconciliationDiscrepancy = 1500 - 3000 = -1500.00
        // unallocatedBalance = 0.00 (Must strictly represent only positive unallocated residual!)
        // Mathematical equality: 2000 + 1000 + 0 + (-1500) = 1500.00 == totalOutstanding
        Instant d45 = NOW.minus(45, ChronoUnit.DAYS);
        Instant d10 = NOW.minus(10, ChronoUnit.DAYS);

        CustomerLedgerEntry debit1 = CustomerLedgerEntry.builder().id(101L).entryType("DEBIT").amount(new BigDecimal("2000.00")).createdAt(d45).build();
        CustomerLedgerEntry debit2 = CustomerLedgerEntry.builder().id(102L).entryType("DEBIT").amount(new BigDecimal("1000.00")).createdAt(d10).build();

        when(customerLedgerEntryRepository.findByTenantIdAndCustomerIdOrderByCreatedAtAscIdAsc(TENANT_ID, 20L))
                .thenReturn(List.of(debit1, debit2));

        CustomerUdhariSummaryDto summary = analyticsService.generateCustomerUdhariSummary(TENANT_ID);

        CustomerAgingDto aging = summary.getTopDebtors().get(0);
        assertThat(aging.getCurrent0To30()).isEqualByComparingTo("1000.00");
        assertThat(aging.getDays31To60()).isEqualByComparingTo("2000.00");
        assertThat(aging.getDays61To90()).isEqualByComparingTo("0.00");
        assertThat(aging.getDaysOver90()).isEqualByComparingTo("0.00");

        // Discrepancy exposed explicitly; unallocatedBalance must remain 0.00 (no negative amount)
        assertThat(aging.getReconciliationDiscrepancy()).isEqualByComparingTo("-1500.00");
        assertThat(aging.getUnallocatedBalance()).isEqualByComparingTo("0.00");

        // Mathematical equality verification: aged + unallocated + discrepancy == totalOutstanding
        BigDecimal reconstructedTotal = aging.getCurrent0To30()
                .add(aging.getDays31To60())
                .add(aging.getDays61To90())
                .add(aging.getDaysOver90())
                .add(aging.getUnallocatedBalance())
                .add(aging.getReconciliationDiscrepancy());
        assertThat(reconstructedTotal).isEqualByComparingTo(aging.getTotalOutstanding());
        assertThat(reconstructedTotal).isEqualByComparingTo("1500.00");

        // Summary-level discrepancy aggregation
        assertThat(summary.getTotalReconciliationDiscrepancy()).isEqualByComparingTo("-1500.00");
        assertThat(summary.getAgingUnallocatedBalance()).isEqualByComparingTo("0.00");

        // Summary-level universal reconciliation formula:
        BigDecimal summaryReconstructed = summary.getAgingCurrent0To30Days()
                .add(summary.getAging31To60Days())
                .add(summary.getAging61To90Days())
                .add(summary.getAgingOver90Days())
                .add(summary.getAgingUnallocatedBalance())
                .add(summary.getTotalReconciliationDiscrepancy());
        assertThat(summaryReconstructed).isEqualByComparingTo(summary.getTotalOutstandingBalance());
    }

    @Test
    @DisplayName("Phase 2.1.1 — Customer Udhari: Multiple credit origins (CASH, UPI repayments) properly settle FIFO debits")
    void testCustomerUdhari_SupportedCreditOrigins() {
        Customer customer = Customer.builder()
                .id(30L)
                .tenantId(TENANT_ID)
                .name("Deepak Sharma")
                .phone("9876543444")
                .creditLimit(new BigDecimal("10000.00"))
                .currentBalance(new BigDecimal("2000.00"))
                .build();

        when(customerRepository.countCustomersWithOutstandingBalance(TENANT_ID)).thenReturn(1L);
        when(customerRepository.getTotalOutstandingBalance(TENANT_ID)).thenReturn(new BigDecimal("2000.00"));
        when(customerRepository.getTotalCreditLimitForDebtors(TENANT_ID)).thenReturn(new BigDecimal("10000.00"));
        when(customerRepository.findByTenantIdAndCurrentBalanceGreaterThanOrderByCurrentBalanceDesc(eq(TENANT_ID), eq(BigDecimal.ZERO)))
                .thenReturn(List.of(customer));

        Instant d80 = NOW.minus(80, ChronoUnit.DAYS);
        Instant d25 = NOW.minus(25, ChronoUnit.DAYS);
        Instant d15 = NOW.minus(15, ChronoUnit.DAYS);
        Instant d5 = NOW.minus(5, ChronoUnit.DAYS);

        // Debit 1: 3000 (80 days ago, 61-90)
        // Debit 2: 2000 (25 days ago, 0-30)
        // Total Debits = 5000.00
        // Credit 1: CASH repayment 1800 (15 days ago)
        // Credit 2: UPI repayment 1200 (5 days ago)
        // Total Credits = 3000.00 (completely settles Debit 1 of 3000)
        // Remaining balance = 2000.00 from Debit 2 (0-30 days)
        CustomerLedgerEntry debit1 = CustomerLedgerEntry.builder().id(201L).entryType("DEBIT").amount(new BigDecimal("3000.00")).paymentMethod("CREDIT_SALE").notes("Sale INV-1001").createdAt(d80).build();
        CustomerLedgerEntry debit2 = CustomerLedgerEntry.builder().id(202L).entryType("DEBIT").amount(new BigDecimal("2000.00")).paymentMethod("CREDIT_SALE").notes("Sale INV-1002").createdAt(d25).build();
        CustomerLedgerEntry credit1 = CustomerLedgerEntry.builder().id(203L).entryType("CREDIT").amount(new BigDecimal("1800.00")).paymentMethod("CASH").notes("Cash repayment").createdAt(d15).build();
        CustomerLedgerEntry credit2 = CustomerLedgerEntry.builder().id(204L).entryType("CREDIT").amount(new BigDecimal("1200.00")).paymentMethod("UPI").notes("UPI repayment").createdAt(d5).build();

        when(customerLedgerEntryRepository.findByTenantIdAndCustomerIdOrderByCreatedAtAscIdAsc(TENANT_ID, 30L))
                .thenReturn(List.of(debit1, debit2, credit1, credit2));

        CustomerUdhariSummaryDto summary = analyticsService.generateCustomerUdhariSummary(TENANT_ID);

        CustomerAgingDto aging = summary.getTopDebtors().get(0);
        assertThat(aging.getCurrent0To30()).isEqualByComparingTo("2000.00");
        assertThat(aging.getDays31To60()).isEqualByComparingTo("0.00");
        assertThat(aging.getDays61To90()).isEqualByComparingTo("0.00");
        assertThat(aging.getDaysOver90()).isEqualByComparingTo("0.00");
        assertThat(aging.getUnallocatedBalance()).isEqualByComparingTo("0.00");
        assertThat(aging.getReconciliationDiscrepancy()).isEqualByComparingTo("0.00");
    }

    @Test
    @DisplayName("Phase 2.1.2 — Option A FIFO Comparator: DEBIT before CREDIT when CREDIT has lower ID at same timestamp")
    void testCustomerUdhari_OptionAFifoComparator_CreditLowerIdThanDebit() {
        Customer customer = Customer.builder()
                .id(40L)
                .tenantId(TENANT_ID)
                .name("Suresh Raina")
                .phone("9876543555")
                .creditLimit(new BigDecimal("10000.00"))
                .currentBalance(new BigDecimal("1000.00"))
                .build();

        when(customerRepository.countCustomersWithOutstandingBalance(TENANT_ID)).thenReturn(1L);
        when(customerRepository.getTotalOutstandingBalance(TENANT_ID)).thenReturn(new BigDecimal("1000.00"));
        when(customerRepository.getTotalCreditLimitForDebtors(TENANT_ID)).thenReturn(new BigDecimal("10000.00"));
        when(customerRepository.findByTenantIdAndCurrentBalanceGreaterThanOrderByCurrentBalanceDesc(eq(TENANT_ID), eq(BigDecimal.ZERO)))
                .thenReturn(List.of(customer));

        Instant exactSameInstant = NOW.minus(15, ChronoUnit.DAYS);

        // Crucial test condition:
        // credit1 has lower ID (1L) than debit1 (2L) at exact same millisecond!
        // Under Option A (createdAt ASC -> DEBIT before CREDIT -> id ASC):
        // debit1 (DEBIT 1500) must be evaluated FIRST.
        // credit1 (CREDIT 500) is evaluated SECOND and immediately settles 500 of debit1.
        // Remaining unpaid debit is 1000.00 at 15 days (current0To30).
        CustomerLedgerEntry credit1 = CustomerLedgerEntry.builder()
                .id(1L)
                .entryType("CREDIT")
                .amount(new BigDecimal("500.00"))
                .paymentMethod("CASH")
                .createdAt(exactSameInstant)
                .build();

        CustomerLedgerEntry debit1 = CustomerLedgerEntry.builder()
                .id(2L)
                .entryType("DEBIT")
                .amount(new BigDecimal("1500.00"))
                .paymentMethod("CREDIT_SALE")
                .createdAt(exactSameInstant)
                .build();

        // Pass credit1 first in the repository list to test in-memory sorting
        when(customerLedgerEntryRepository.findByTenantIdAndCustomerIdOrderByCreatedAtAscIdAsc(TENANT_ID, 40L))
                .thenReturn(List.of(credit1, debit1));

        CustomerUdhariSummaryDto summary = analyticsService.generateCustomerUdhariSummary(TENANT_ID);

        CustomerAgingDto aging = summary.getTopDebtors().get(0);
        assertThat(aging.getCurrent0To30()).isEqualByComparingTo("1000.00");
        assertThat(aging.getDays31To60()).isEqualByComparingTo("0.00");
        assertThat(aging.getDays61To90()).isEqualByComparingTo("0.00");
        assertThat(aging.getDaysOver90()).isEqualByComparingTo("0.00");
        assertThat(aging.getUnallocatedBalance()).isEqualByComparingTo("0.00");
        assertThat(aging.getReconciliationDiscrepancy()).isEqualByComparingTo("0.00");
    }

    @Test
    @DisplayName("Phase 2.1.2 — Multi-Customer Summary: Exact reconciliation without double-counting discrepancies")
    void testCustomerUdhari_MultipleCustomers_FullReconciliationSummary() {
        // Customer 1: Exact Match (balance = 2000, debits = 2000)
        Customer c1 = Customer.builder().id(101L).tenantId(TENANT_ID).name("Cust 1").currentBalance(new BigDecimal("2000.00")).creditLimit(new BigDecimal("5000.00")).build();
        // Customer 2: Positive unallocated residual (balance = 3000, debits = 2000 -> unallocated = 1000)
        Customer c2 = Customer.builder().id(102L).tenantId(TENANT_ID).name("Cust 2").currentBalance(new BigDecimal("3000.00")).creditLimit(new BigDecimal("5000.00")).build();
        // Customer 3: Negative reconciliation discrepancy (balance = 1000, debits = 1800 -> discrepancy = -800, unallocated = 0)
        Customer c3 = Customer.builder().id(103L).tenantId(TENANT_ID).name("Cust 3").currentBalance(new BigDecimal("1000.00")).creditLimit(new BigDecimal("5000.00")).build();

        when(customerRepository.countCustomersWithOutstandingBalance(TENANT_ID)).thenReturn(3L);
        when(customerRepository.getTotalOutstandingBalance(TENANT_ID)).thenReturn(new BigDecimal("6000.00"));
        when(customerRepository.getTotalCreditLimitForDebtors(TENANT_ID)).thenReturn(new BigDecimal("15000.00"));
        when(customerRepository.findByTenantIdAndCurrentBalanceGreaterThanOrderByCurrentBalanceDesc(eq(TENANT_ID), eq(BigDecimal.ZERO)))
                .thenReturn(List.of(c1, c2, c3));

        Instant d10 = NOW.minus(10, ChronoUnit.DAYS);
        Instant d45 = NOW.minus(45, ChronoUnit.DAYS);
        Instant d70 = NOW.minus(70, ChronoUnit.DAYS);

        // c1 entries: 2000 debit at d10
        CustomerLedgerEntry c1Debit = CustomerLedgerEntry.builder().id(301L).entryType("DEBIT").amount(new BigDecimal("2000.00")).createdAt(d10).build();
        when(customerLedgerEntryRepository.findByTenantIdAndCustomerIdOrderByCreatedAtAscIdAsc(TENANT_ID, 101L)).thenReturn(List.of(c1Debit));

        // c2 entries: 2000 debit at d45
        CustomerLedgerEntry c2Debit = CustomerLedgerEntry.builder().id(302L).entryType("DEBIT").amount(new BigDecimal("2000.00")).createdAt(d45).build();
        when(customerLedgerEntryRepository.findByTenantIdAndCustomerIdOrderByCreatedAtAscIdAsc(TENANT_ID, 102L)).thenReturn(List.of(c2Debit));

        // c3 entries: 1800 debit at d70
        CustomerLedgerEntry c3Debit = CustomerLedgerEntry.builder().id(303L).entryType("DEBIT").amount(new BigDecimal("1800.00")).createdAt(d70).build();
        when(customerLedgerEntryRepository.findByTenantIdAndCustomerIdOrderByCreatedAtAscIdAsc(TENANT_ID, 103L)).thenReturn(List.of(c3Debit));

        CustomerUdhariSummaryDto summary = analyticsService.generateCustomerUdhariSummary(TENANT_ID);

        // Portfolio Aging Totals:
        assertThat(summary.getAgingCurrent0To30Days()).isEqualByComparingTo("2000.00"); // from c1
        assertThat(summary.getAging31To60Days()).isEqualByComparingTo("2000.00");      // from c2
        assertThat(summary.getAging61To90Days()).isEqualByComparingTo("1800.00");      // from c3
        assertThat(summary.getAgingOver90Days()).isEqualByComparingTo("0.00");

        // Positive unallocated is ONLY c2's 1000.00 (not contaminated by negative discrepancy)
        assertThat(summary.getAgingUnallocatedBalance()).isEqualByComparingTo("1000.00");

        // Negative discrepancy is ONLY c3's -800.00 (separate signed field)
        assertThat(summary.getTotalReconciliationDiscrepancy()).isEqualByComparingTo("-800.00");

        // Grand total verification: 2000 + 2000 + 1800 + 1000 + (-800) = 6000.00
        BigDecimal summaryReconstructed = summary.getAgingCurrent0To30Days()
                .add(summary.getAging31To60Days())
                .add(summary.getAging61To90Days())
                .add(summary.getAgingOver90Days())
                .add(summary.getAgingUnallocatedBalance())
                .add(summary.getTotalReconciliationDiscrepancy());

        assertThat(summaryReconstructed).isEqualByComparingTo(summary.getTotalOutstandingBalance());
        assertThat(summaryReconstructed).isEqualByComparingTo("6000.00");
    }

    // =========================================================================
    // PHASE 2.1.3: CUSTOMER ADVANCE ACCOUNTING SCENARIOS (1 to 8)
    // =========================================================================

    @Test
    @DisplayName("Phase 2.1.3 — Scenario 1: Normal fully reconciled debt")
    void testCustomerUdhari_Scenario1_NormalFullyReconciledDebt() {
        Customer c = Customer.builder().id(501L).tenantId(TENANT_ID).name("Scenario 1 Cust")
                .currentBalance(new BigDecimal("2000.00")).creditLimit(new BigDecimal("5000.00")).build();

        when(customerRepository.countCustomersWithOutstandingBalance(TENANT_ID)).thenReturn(1L);
        when(customerRepository.getTotalOutstandingBalance(TENANT_ID)).thenReturn(new BigDecimal("2000.00"));
        when(customerRepository.findByTenantIdAndCurrentBalanceGreaterThanOrderByCurrentBalanceDesc(eq(TENANT_ID), eq(BigDecimal.ZERO)))
                .thenReturn(List.of(c));

        CustomerLedgerEntry d1 = CustomerLedgerEntry.builder().id(601L).entryType("DEBIT")
                .amount(new BigDecimal("2000.00")).createdAt(NOW.minus(10, ChronoUnit.DAYS)).build();
        when(customerLedgerEntryRepository.findByTenantIdAndCustomerIdOrderByCreatedAtAscIdAsc(TENANT_ID, 501L))
                .thenReturn(List.of(d1));

        CustomerUdhariSummaryDto summary = analyticsService.generateCustomerUdhariSummary(TENANT_ID);
        CustomerAgingDto dto = summary.getTopDebtors().get(0);

        assertThat(dto.getTotalOutstanding()).isEqualByComparingTo("2000.00");
        assertThat(dto.getCurrent0To30()).isEqualByComparingTo("2000.00");
        assertThat(dto.getUnappliedAdvance()).isEqualByComparingTo("0.00");
        assertThat(dto.getUnallocatedBalance()).isEqualByComparingTo("0.00");
        assertThat(dto.getReconciliationDiscrepancy()).isEqualByComparingTo("0.00");

        // Identity check: balance == buckets - advance + unallocated + discrepancy
        BigDecimal reconstructed = dto.getCurrent0To30().subtract(dto.getUnappliedAdvance())
                .add(dto.getUnallocatedBalance()).add(dto.getReconciliationDiscrepancy());
        assertThat(reconstructed).isEqualByComparingTo(c.getCurrentBalance());
    }

    @Test
    @DisplayName("Phase 2.1.3 — Scenario 2: Partial payment")
    void testCustomerUdhari_Scenario2_PartialPayment() {
        Customer c = Customer.builder().id(502L).tenantId(TENANT_ID).name("Scenario 2 Cust")
                .currentBalance(new BigDecimal("1500.00")).creditLimit(new BigDecimal("5000.00")).build();

        when(customerRepository.countCustomersWithOutstandingBalance(TENANT_ID)).thenReturn(1L);
        when(customerRepository.getTotalOutstandingBalance(TENANT_ID)).thenReturn(new BigDecimal("1500.00"));
        when(customerRepository.findByTenantIdAndCurrentBalanceGreaterThanOrderByCurrentBalanceDesc(eq(TENANT_ID), eq(BigDecimal.ZERO)))
                .thenReturn(List.of(c));

        CustomerLedgerEntry d1 = CustomerLedgerEntry.builder().id(602L).entryType("DEBIT")
                .amount(new BigDecimal("2000.00")).createdAt(NOW.minus(20, ChronoUnit.DAYS)).build();
        CustomerLedgerEntry c1 = CustomerLedgerEntry.builder().id(603L).entryType("CREDIT")
                .amount(new BigDecimal("500.00")).paymentMethod("CASH").createdAt(NOW.minus(10, ChronoUnit.DAYS)).build();
        when(customerLedgerEntryRepository.findByTenantIdAndCustomerIdOrderByCreatedAtAscIdAsc(TENANT_ID, 502L))
                .thenReturn(List.of(d1, c1));

        CustomerUdhariSummaryDto summary = analyticsService.generateCustomerUdhariSummary(TENANT_ID);
        CustomerAgingDto dto = summary.getTopDebtors().get(0);

        assertThat(dto.getTotalOutstanding()).isEqualByComparingTo("1500.00");
        assertThat(dto.getCurrent0To30()).isEqualByComparingTo("1500.00");
        assertThat(dto.getUnappliedAdvance()).isEqualByComparingTo("0.00");
        assertThat(dto.getUnallocatedBalance()).isEqualByComparingTo("0.00");
        assertThat(dto.getReconciliationDiscrepancy()).isEqualByComparingTo("0.00");

        BigDecimal reconstructed = dto.getCurrent0To30().subtract(dto.getUnappliedAdvance())
                .add(dto.getUnallocatedBalance()).add(dto.getReconciliationDiscrepancy());
        assertThat(reconstructed).isEqualByComparingTo(c.getCurrentBalance());
    }

    @Test
    @DisplayName("Phase 2.1.3 — Scenario 3: Full payment")
    void testCustomerUdhari_Scenario3_FullPayment() {
        Customer c = Customer.builder().id(503L).tenantId(TENANT_ID).name("Scenario 3 Cust")
                .currentBalance(BigDecimal.ZERO).creditLimit(new BigDecimal("5000.00")).build();

        when(customerRepository.countCustomersWithOutstandingBalance(TENANT_ID)).thenReturn(0L);
        when(customerRepository.getTotalOutstandingBalance(TENANT_ID)).thenReturn(BigDecimal.ZERO);
        when(customerRepository.findByTenantIdAndCurrentBalanceGreaterThanOrderByCurrentBalanceDesc(eq(TENANT_ID), eq(BigDecimal.ZERO)))
                .thenReturn(List.of(c));

        CustomerLedgerEntry d1 = CustomerLedgerEntry.builder().id(604L).entryType("DEBIT")
                .amount(new BigDecimal("2000.00")).createdAt(NOW.minus(20, ChronoUnit.DAYS)).build();
        CustomerLedgerEntry c1 = CustomerLedgerEntry.builder().id(605L).entryType("CREDIT")
                .amount(new BigDecimal("2000.00")).paymentMethod("UPI").createdAt(NOW.minus(10, ChronoUnit.DAYS)).build();
        when(customerLedgerEntryRepository.findByTenantIdAndCustomerIdOrderByCreatedAtAscIdAsc(TENANT_ID, 503L))
                .thenReturn(List.of(d1, c1));

        CustomerUdhariSummaryDto summary = analyticsService.generateCustomerUdhariSummary(TENANT_ID);
        CustomerAgingDto dto = summary.getTopDebtors().get(0);

        assertThat(dto.getTotalOutstanding()).isEqualByComparingTo("0.00");
        assertThat(dto.getCurrent0To30()).isEqualByComparingTo("0.00");
        assertThat(dto.getUnappliedAdvance()).isEqualByComparingTo("0.00");
        assertThat(dto.getUnallocatedBalance()).isEqualByComparingTo("0.00");
        assertThat(dto.getReconciliationDiscrepancy()).isEqualByComparingTo("0.00");

        BigDecimal reconstructed = dto.getCurrent0To30().subtract(dto.getUnappliedAdvance())
                .add(dto.getUnallocatedBalance()).add(dto.getReconciliationDiscrepancy());
        assertThat(reconstructed).isEqualByComparingTo(c.getCurrentBalance());
    }

    @Test
    @DisplayName("Phase 2.1.3 — Scenario 4: Overpayment producing genuine customer advance (Scenario A)")
    void testCustomerUdhari_Scenario4_OverpaymentProducingCustomerAdvance() {
        // Debt: 5000, Payment: 8000 -> Balance: -3000.00
        Customer c = Customer.builder().id(504L).tenantId(TENANT_ID).name("Advance Cust")
                .currentBalance(new BigDecimal("-3000.00")).creditLimit(new BigDecimal("5000.00")).build();

        when(customerRepository.countCustomersWithOutstandingBalance(TENANT_ID)).thenReturn(0L);
        when(customerRepository.getTotalOutstandingBalance(TENANT_ID)).thenReturn(BigDecimal.ZERO);
        when(customerRepository.findByTenantIdAndCurrentBalanceGreaterThanOrderByCurrentBalanceDesc(eq(TENANT_ID), eq(BigDecimal.ZERO)))
                .thenReturn(List.of());
        when(customerRepository.findByTenantIdAndCurrentBalanceLessThanOrderByCurrentBalanceAsc(eq(TENANT_ID), eq(BigDecimal.ZERO)))
                .thenReturn(List.of(c));

        CustomerLedgerEntry d1 = CustomerLedgerEntry.builder().id(606L).entryType("DEBIT")
                .amount(new BigDecimal("5000.00")).createdAt(NOW.minus(20, ChronoUnit.DAYS)).build();
        CustomerLedgerEntry c1 = CustomerLedgerEntry.builder().id(607L).entryType("CREDIT")
                .amount(new BigDecimal("8000.00")).paymentMethod("CASH").createdAt(NOW.minus(10, ChronoUnit.DAYS)).build();
        when(customerLedgerEntryRepository.findByTenantIdAndCustomerIdOrderByCreatedAtAscIdAsc(TENANT_ID, 504L))
                .thenReturn(List.of(d1, c1));

        CustomerUdhariSummaryDto summary = analyticsService.generateCustomerUdhariSummary(TENANT_ID);
        CustomerAgingDto dto = summary.getTopDebtors().get(0);

        // Required interpretation:
        // Outstanding receivable: 0
        // Customer advance credit: 3000
        // Reconciliation discrepancy: 0
        assertThat(dto.getTotalOutstanding()).isEqualByComparingTo("0.00");
        assertThat(dto.getCurrent0To30()).isEqualByComparingTo("0.00");
        assertThat(dto.getUnappliedAdvance()).isEqualByComparingTo("3000.00");
        assertThat(dto.getUnallocatedBalance()).isEqualByComparingTo("0.00");
        assertThat(dto.getReconciliationDiscrepancy()).isEqualByComparingTo("0.00");

        // Identity check: balance (-3000) == 0 - 3000 + 0 + 0
        BigDecimal reconstructed = dto.getCurrent0To30().subtract(dto.getUnappliedAdvance())
                .add(dto.getUnallocatedBalance()).add(dto.getReconciliationDiscrepancy());
        assertThat(reconstructed).isEqualByComparingTo(c.getCurrentBalance());

        // Portfolio advance total is aggregated
        assertThat(summary.getTotalCustomerAdvance()).isEqualByComparingTo("3000.00");
    }

    @Test
    @DisplayName("Phase 2.1.3 — Scenario 5: Advance payment before a future credit sale")
    void testCustomerUdhari_Scenario5_AdvancePaymentBeforeFutureCreditSale() {
        // Initial advance: 3000 at day 20. Future credit sale: 2000 at day 10. Balance: -1000.00
        Customer c = Customer.builder().id(505L).tenantId(TENANT_ID).name("Advance Before Sale Cust")
                .currentBalance(new BigDecimal("-1000.00")).creditLimit(new BigDecimal("5000.00")).build();

        when(customerRepository.countCustomersWithOutstandingBalance(TENANT_ID)).thenReturn(0L);
        when(customerRepository.getTotalOutstandingBalance(TENANT_ID)).thenReturn(BigDecimal.ZERO);
        when(customerRepository.findByTenantIdAndCurrentBalanceGreaterThanOrderByCurrentBalanceDesc(eq(TENANT_ID), eq(BigDecimal.ZERO)))
                .thenReturn(List.of());
        when(customerRepository.findByTenantIdAndCurrentBalanceLessThanOrderByCurrentBalanceAsc(eq(TENANT_ID), eq(BigDecimal.ZERO)))
                .thenReturn(List.of(c));

        CustomerLedgerEntry advanceCredit = CustomerLedgerEntry.builder().id(608L).entryType("CREDIT")
                .amount(new BigDecimal("3000.00")).paymentMethod("UPI").createdAt(NOW.minus(20, ChronoUnit.DAYS)).build();
        CustomerLedgerEntry futureSale = CustomerLedgerEntry.builder().id(609L).entryType("DEBIT")
                .amount(new BigDecimal("2000.00")).createdAt(NOW.minus(10, ChronoUnit.DAYS)).build();
        when(customerLedgerEntryRepository.findByTenantIdAndCustomerIdOrderByCreatedAtAscIdAsc(TENANT_ID, 505L))
                .thenReturn(List.of(advanceCredit, futureSale));

        CustomerUdhariSummaryDto summary = analyticsService.generateCustomerUdhariSummary(TENANT_ID);
        CustomerAgingDto dto = summary.getTopDebtors().get(0);

        assertThat(dto.getTotalOutstanding()).isEqualByComparingTo("0.00");
        assertThat(dto.getCurrent0To30()).isEqualByComparingTo("0.00");
        assertThat(dto.getUnappliedAdvance()).isEqualByComparingTo("1000.00");
        assertThat(dto.getUnallocatedBalance()).isEqualByComparingTo("0.00");
        assertThat(dto.getReconciliationDiscrepancy()).isEqualByComparingTo("0.00");

        BigDecimal reconstructed = dto.getCurrent0To30().subtract(dto.getUnappliedAdvance())
                .add(dto.getUnallocatedBalance()).add(dto.getReconciliationDiscrepancy());
        assertThat(reconstructed).isEqualByComparingTo(c.getCurrentBalance());
    }

    @Test
    @DisplayName("Phase 2.1.3 — Scenario 6: Positive unexplained balance residual (Scenario B)")
    void testCustomerUdhari_Scenario6_PositiveUnexplainedBalanceResidual() {
        // Customer balance: 8000, ledger open debits: 5000 -> unexplained residual: 3000
        Customer c = Customer.builder().id(506L).tenantId(TENANT_ID).name("Scenario B Cust")
                .currentBalance(new BigDecimal("8000.00")).creditLimit(new BigDecimal("10000.00")).build();

        when(customerRepository.countCustomersWithOutstandingBalance(TENANT_ID)).thenReturn(1L);
        when(customerRepository.getTotalOutstandingBalance(TENANT_ID)).thenReturn(new BigDecimal("8000.00"));
        when(customerRepository.findByTenantIdAndCurrentBalanceGreaterThanOrderByCurrentBalanceDesc(eq(TENANT_ID), eq(BigDecimal.ZERO)))
                .thenReturn(List.of(c));

        CustomerLedgerEntry d1 = CustomerLedgerEntry.builder().id(610L).entryType("DEBIT")
                .amount(new BigDecimal("5000.00")).createdAt(NOW.minus(15, ChronoUnit.DAYS)).build();
        when(customerLedgerEntryRepository.findByTenantIdAndCustomerIdOrderByCreatedAtAscIdAsc(TENANT_ID, 506L))
                .thenReturn(List.of(d1));

        CustomerUdhariSummaryDto summary = analyticsService.generateCustomerUdhariSummary(TENANT_ID);
        CustomerAgingDto dto = summary.getTopDebtors().get(0);

        // Verified interpretation:
        // Outstanding receivable: 8000
        // Open debit bucket: 5000
        // Unallocated positive residual: 3000
        // Unapplied advance credit: 0 (no credit entries)
        // Discrepancy: 0
        assertThat(dto.getTotalOutstanding()).isEqualByComparingTo("8000.00");
        assertThat(dto.getCurrent0To30()).isEqualByComparingTo("5000.00");
        assertThat(dto.getUnallocatedBalance()).isEqualByComparingTo("3000.00");
        assertThat(dto.getUnappliedAdvance()).isEqualByComparingTo("0.00");
        assertThat(dto.getReconciliationDiscrepancy()).isEqualByComparingTo("0.00");

        BigDecimal reconstructed = dto.getCurrent0To30().subtract(dto.getUnappliedAdvance())
                .add(dto.getUnallocatedBalance()).add(dto.getReconciliationDiscrepancy());
        assertThat(reconstructed).isEqualByComparingTo(c.getCurrentBalance());
    }

    @Test
    @DisplayName("Phase 2.1.3 — Scenario 7: Negative unexplained reconciliation discrepancy (Scenario C)")
    void testCustomerUdhari_Scenario7_NegativeUnexplainedReconciliationDiscrepancy() {
        // Customer balance: 3500, ledger open debits: 5000, 0 credits -> discrepancy: -1500
        Customer c = Customer.builder().id(507L).tenantId(TENANT_ID).name("Scenario C Cust")
                .currentBalance(new BigDecimal("3500.00")).creditLimit(new BigDecimal("10000.00")).build();

        when(customerRepository.countCustomersWithOutstandingBalance(TENANT_ID)).thenReturn(1L);
        when(customerRepository.getTotalOutstandingBalance(TENANT_ID)).thenReturn(new BigDecimal("3500.00"));
        when(customerRepository.findByTenantIdAndCurrentBalanceGreaterThanOrderByCurrentBalanceDesc(eq(TENANT_ID), eq(BigDecimal.ZERO)))
                .thenReturn(List.of(c));

        CustomerLedgerEntry d1 = CustomerLedgerEntry.builder().id(611L).entryType("DEBIT")
                .amount(new BigDecimal("5000.00")).createdAt(NOW.minus(15, ChronoUnit.DAYS)).build();
        when(customerLedgerEntryRepository.findByTenantIdAndCustomerIdOrderByCreatedAtAscIdAsc(TENANT_ID, 507L))
                .thenReturn(List.of(d1));

        CustomerUdhariSummaryDto summary = analyticsService.generateCustomerUdhariSummary(TENANT_ID);
        CustomerAgingDto dto = summary.getTopDebtors().get(0);

        assertThat(dto.getTotalOutstanding()).isEqualByComparingTo("3500.00");
        assertThat(dto.getCurrent0To30()).isEqualByComparingTo("5000.00");
        assertThat(dto.getUnallocatedBalance()).isEqualByComparingTo("0.00");
        assertThat(dto.getUnappliedAdvance()).isEqualByComparingTo("0.00");
        assertThat(dto.getReconciliationDiscrepancy()).isEqualByComparingTo("-1500.00");

        // Identity check: 5000 - 0 + 0 + (-1500) = 3500 == balance
        BigDecimal reconstructed = dto.getCurrent0To30().subtract(dto.getUnappliedAdvance())
                .add(dto.getUnallocatedBalance()).add(dto.getReconciliationDiscrepancy());
        assertThat(reconstructed).isEqualByComparingTo(c.getCurrentBalance());
    }

    @Test
    @DisplayName("Phase 2.1.3 — Scenario 8: Multiple customers summarized together with advance, unallocated, discrepancy, and normal")
    void testCustomerUdhari_Scenario8_MultipleCustomersSummarizedTogether() {
        // c1: Normal reconciled (balance 2000, debit 2000)
        Customer c1 = Customer.builder().id(701L).tenantId(TENANT_ID).name("C1 Reconciled")
                .currentBalance(new BigDecimal("2000.00")).creditLimit(new BigDecimal("5000.00")).build();
        // c2: Advance customer (balance -3000, debit 5000, credit 8000 -> advance 3000)
        Customer c2 = Customer.builder().id(702L).tenantId(TENANT_ID).name("C2 Advance")
                .currentBalance(new BigDecimal("-3000.00")).creditLimit(new BigDecimal("5000.00")).build();
        // c3: Unexplained positive (balance 8000, debit 5000 -> unallocated 3000)
        Customer c3 = Customer.builder().id(703L).tenantId(TENANT_ID).name("C3 Unallocated")
                .currentBalance(new BigDecimal("8000.00")).creditLimit(new BigDecimal("10000.00")).build();
        // c4: Discrepancy (balance 3500, debit 5000 -> discrepancy -1500)
        Customer c4 = Customer.builder().id(704L).tenantId(TENANT_ID).name("C4 Discrepancy")
                .currentBalance(new BigDecimal("3500.00")).creditLimit(new BigDecimal("10000.00")).build();

        when(customerRepository.countCustomersWithOutstandingBalance(TENANT_ID)).thenReturn(3L);
        when(customerRepository.getTotalOutstandingBalance(TENANT_ID)).thenReturn(new BigDecimal("13500.00")); // 2000 + 8000 + 3500
        when(customerRepository.findByTenantIdAndCurrentBalanceGreaterThanOrderByCurrentBalanceDesc(eq(TENANT_ID), eq(BigDecimal.ZERO)))
                .thenReturn(List.of(c1, c3, c4));
        when(customerRepository.findByTenantIdAndCurrentBalanceLessThanOrderByCurrentBalanceAsc(eq(TENANT_ID), eq(BigDecimal.ZERO)))
                .thenReturn(List.of(c2));

        // c1 ledger
        CustomerLedgerEntry d_c1 = CustomerLedgerEntry.builder().id(801L).entryType("DEBIT")
                .amount(new BigDecimal("2000.00")).createdAt(NOW.minus(10, ChronoUnit.DAYS)).build();
        when(customerLedgerEntryRepository.findByTenantIdAndCustomerIdOrderByCreatedAtAscIdAsc(TENANT_ID, 701L))
                .thenReturn(List.of(d_c1));

        // c2 ledger (debit 5000, credit 8000)
        CustomerLedgerEntry d_c2 = CustomerLedgerEntry.builder().id(802L).entryType("DEBIT")
                .amount(new BigDecimal("5000.00")).createdAt(NOW.minus(25, ChronoUnit.DAYS)).build();
        CustomerLedgerEntry c_c2 = CustomerLedgerEntry.builder().id(803L).entryType("CREDIT")
                .amount(new BigDecimal("8000.00")).paymentMethod("CASH").createdAt(NOW.minus(15, ChronoUnit.DAYS)).build();
        when(customerLedgerEntryRepository.findByTenantIdAndCustomerIdOrderByCreatedAtAscIdAsc(TENANT_ID, 702L))
                .thenReturn(List.of(d_c2, c_c2));

        // c3 ledger (debit 5000 at day 45 -> days31To60)
        CustomerLedgerEntry d_c3 = CustomerLedgerEntry.builder().id(804L).entryType("DEBIT")
                .amount(new BigDecimal("5000.00")).createdAt(NOW.minus(45, ChronoUnit.DAYS)).build();
        when(customerLedgerEntryRepository.findByTenantIdAndCustomerIdOrderByCreatedAtAscIdAsc(TENANT_ID, 703L))
                .thenReturn(List.of(d_c3));

        // c4 ledger (debit 5000 at day 75 -> days61To90)
        CustomerLedgerEntry d_c4 = CustomerLedgerEntry.builder().id(805L).entryType("DEBIT")
                .amount(new BigDecimal("5000.00")).createdAt(NOW.minus(75, ChronoUnit.DAYS)).build();
        when(customerLedgerEntryRepository.findByTenantIdAndCustomerIdOrderByCreatedAtAscIdAsc(TENANT_ID, 704L))
                .thenReturn(List.of(d_c4));

        CustomerUdhariSummaryDto summary = analyticsService.generateCustomerUdhariSummary(TENANT_ID);

        // Verify summary fields
        assertThat(summary.getAgingCurrent0To30Days()).isEqualByComparingTo("2000.00"); // from c1
        assertThat(summary.getAging31To60Days()).isEqualByComparingTo("5000.00");      // from c3
        assertThat(summary.getAging61To90Days()).isEqualByComparingTo("5000.00");      // from c4
        assertThat(summary.getAgingOver90Days()).isEqualByComparingTo("0.00");

        // Advance is strictly isolated in totalCustomerAdvance
        assertThat(summary.getTotalCustomerAdvance()).isEqualByComparingTo("3000.00");

        // Unallocated is strictly isolated in agingUnallocatedBalance
        assertThat(summary.getAgingUnallocatedBalance()).isEqualByComparingTo("3000.00");

        // Discrepancy is strictly isolated in totalReconciliationDiscrepancy
        assertThat(summary.getTotalReconciliationDiscrepancy()).isEqualByComparingTo("-1500.00");

        // Total recorded outstanding receivables (sum of positive balances: 2000 + 8000 + 3500 = 13500)
        assertThat(summary.getTotalOutstandingBalance()).isEqualByComparingTo("13500.00");

        // Receivable reconciliation: 2000 + 5000 + 5000 + 3000 - 1500 = 13500
        BigDecimal receivableSum = summary.getAgingCurrent0To30Days()
                .add(summary.getAging31To60Days())
                .add(summary.getAging61To90Days())
                .add(summary.getAgingOver90Days())
                .add(summary.getAgingUnallocatedBalance())
                .add(summary.getTotalReconciliationDiscrepancy());
        assertThat(receivableSum).isEqualByComparingTo(summary.getTotalOutstandingBalance());

        // Net portfolio balance identity: 13500 (receivables) - 3000 (advances) = 10500 == net sum of all customer balances
        BigDecimal netPortfolioBalance = receivableSum.subtract(summary.getTotalCustomerAdvance());
        assertThat(netPortfolioBalance).isEqualByComparingTo("10500.00");
        assertThat(summary.getNetPortfolioBalance()).isEqualByComparingTo("10500.00");
    }

    // =========================================================================
    // PHASE 2.1.4: TENANT-LEVEL SUMMARY & CRITICAL MIXED-STATE SCENARIOS
    // =========================================================================

    @Test
    @DisplayName("Phase 2.1.4 — Critical Mixed-State: Customer with positive balance and unapplied advance simultaneously")
    void testCustomerUdhari_Phase214_MixedState_PositiveBalanceWithUnappliedAdvance() {
        // Isolated test data:
        // Customer current balance: ₹1,000
        // Open ledger debits: ₹0
        // Unapplied ledger credit: ₹3,000
        // Unallocated balance: ₹0
        // Reconciliation discrepancy: +₹4,000
        // Per-customer identity: 1,000 = 0 - 3,000 + 0 + 4,000
        Customer c = Customer.builder().id(901L).tenantId(TENANT_ID).name("Mixed State Cust")
                .currentBalance(new BigDecimal("1000.00")).creditLimit(new BigDecimal("5000.00")).build();

        when(customerRepository.countCustomersWithOutstandingBalance(TENANT_ID)).thenReturn(1L);
        when(customerRepository.getTotalOutstandingBalance(TENANT_ID)).thenReturn(new BigDecimal("1000.00"));
        when(customerRepository.findByTenantIdAndCurrentBalanceGreaterThanOrderByCurrentBalanceDesc(eq(TENANT_ID), eq(BigDecimal.ZERO)))
                .thenReturn(List.of(c));
        when(customerRepository.findByTenantIdAndCurrentBalanceLessThanOrderByCurrentBalanceAsc(eq(TENANT_ID), eq(BigDecimal.ZERO)))
                .thenReturn(List.of());

        // Ledger has ONLY credit of 3000.00 (e.g. unapplied payment in ledger, but customer currentBalance is 1000 due to unrecorded manual debit)
        CustomerLedgerEntry creditEntry = CustomerLedgerEntry.builder().id(911L).entryType("CREDIT")
                .amount(new BigDecimal("3000.00")).paymentMethod("CASH").createdAt(NOW.minus(10, ChronoUnit.DAYS)).build();
        when(customerLedgerEntryRepository.findByTenantIdAndCustomerIdOrderByCreatedAtAscIdAsc(TENANT_ID, 901L))
                .thenReturn(List.of(creditEntry));

        CustomerUdhariSummaryDto summary = analyticsService.generateCustomerUdhariSummary(TENANT_ID);
        CustomerAgingDto dto = summary.getTopDebtors().get(0);

        // 1. Customer-level mathematical assertions:
        assertThat(dto.getTotalOutstanding()).isEqualByComparingTo("1000.00");
        assertThat(dto.getCurrent0To30()).isEqualByComparingTo("0.00");
        assertThat(dto.getDays31To60()).isEqualByComparingTo("0.00");
        assertThat(dto.getDays61To90()).isEqualByComparingTo("0.00");
        assertThat(dto.getDaysOver90()).isEqualByComparingTo("0.00");
        assertThat(dto.getUnappliedAdvance()).isEqualByComparingTo("3000.00");
        assertThat(dto.getUnallocatedBalance()).isEqualByComparingTo("0.00");
        assertThat(dto.getReconciliationDiscrepancy()).isEqualByComparingTo("4000.00");

        // Per-customer formula verification: B == D - A + U + Delta (1000 == 0 - 3000 + 0 + 4000)
        BigDecimal customerReconstructed = dto.getCurrent0To30()
                .subtract(dto.getUnappliedAdvance())
                .add(dto.getUnallocatedBalance())
                .add(dto.getReconciliationDiscrepancy());
        assertThat(customerReconstructed).isEqualByComparingTo(c.getCurrentBalance());
        assertThat(customerReconstructed).isEqualByComparingTo("1000.00");

        // 2. Tenant summary level assertions:
        assertThat(summary.getTotalOutstandingBalance()).isEqualByComparingTo("1000.00");
        assertThat(summary.getTotalCustomerAdvance()).isEqualByComparingTo("3000.00");
        assertThat(summary.getAgingUnallocatedBalance()).isEqualByComparingTo("0.00");
        assertThat(summary.getTotalReconciliationDiscrepancy()).isEqualByComparingTo("4000.00");
        assertThat(summary.getNetPortfolioBalance()).isEqualByComparingTo("1000.00");

        // Debtor Gross Receivable Reconciliation:
        // totalOutstandingBalance == (D - A + U + Delta) for all debtors
        BigDecimal debtorReconstructed = (summary.getAgingCurrent0To30Days().add(summary.getAging31To60Days())
                .add(summary.getAging61To90Days()).add(summary.getAgingOver90Days()))
                .subtract(summary.getTotalCustomerAdvance())
                .add(summary.getAgingUnallocatedBalance())
                .add(summary.getTotalReconciliationDiscrepancy());
        assertThat(debtorReconstructed).isEqualByComparingTo(summary.getTotalOutstandingBalance());
    }

    @Test
    @DisplayName("Phase 2.1.4 — Tenant Summary: All mixed financial states aggregated with exact mathematical closure")
    void testCustomerUdhari_Phase214_MixedStates_AllFiveScenariosSummarized() {
        // C1 (Reconciled): Balance 2000, Debit 2000
        Customer c1 = Customer.builder().id(1001L).tenantId(TENANT_ID).name("C1 Reconciled")
                .currentBalance(new BigDecimal("2000.00")).creditLimit(new BigDecimal("5000.00")).build();
        // C2 (Genuine Advance): Balance -3000, Debit 5000, Credit 8000 (Advance 3000)
        Customer c2 = Customer.builder().id(1002L).tenantId(TENANT_ID).name("C2 Advance")
                .currentBalance(new BigDecimal("-3000.00")).creditLimit(new BigDecimal("5000.00")).build();
        // C3 (Unallocated Positive): Balance 8000, Debit 5000 (Unallocated 3000)
        Customer c3 = Customer.builder().id(1003L).tenantId(TENANT_ID).name("C3 Unallocated")
                .currentBalance(new BigDecimal("8000.00")).creditLimit(new BigDecimal("10000.00")).build();
        // C4 (Negative Discrepancy): Balance 3500, Debit 5000 (Discrepancy -1500)
        Customer c4 = Customer.builder().id(1004L).tenantId(TENANT_ID).name("C4 Discrepancy")
                .currentBalance(new BigDecimal("3500.00")).creditLimit(new BigDecimal("10000.00")).build();
        // C5 (Mixed State): Balance 1000, Credit 3000 (Advance 3000, Discrepancy +4000)
        Customer c5 = Customer.builder().id(1005L).tenantId(TENANT_ID).name("C5 Mixed")
                .currentBalance(new BigDecimal("1000.00")).creditLimit(new BigDecimal("5000.00")).build();

        when(customerRepository.countCustomersWithOutstandingBalance(TENANT_ID)).thenReturn(4L);
        // Gross receivables = sum of positive balances: 2000 + 8000 + 3500 + 1000 = 14500.00
        when(customerRepository.getTotalOutstandingBalance(TENANT_ID)).thenReturn(new BigDecimal("14500.00"));
        when(customerRepository.findByTenantIdAndCurrentBalanceGreaterThanOrderByCurrentBalanceDesc(eq(TENANT_ID), eq(BigDecimal.ZERO)))
                .thenReturn(List.of(c3, c4, c1, c5));
        when(customerRepository.findByTenantIdAndCurrentBalanceLessThanOrderByCurrentBalanceAsc(eq(TENANT_ID), eq(BigDecimal.ZERO)))
                .thenReturn(List.of(c2));

        // C1 ledger: 2000 debit
        when(customerLedgerEntryRepository.findByTenantIdAndCustomerIdOrderByCreatedAtAscIdAsc(TENANT_ID, 1001L))
                .thenReturn(List.of(CustomerLedgerEntry.builder().id(1101L).entryType("DEBIT").amount(new BigDecimal("2000.00")).createdAt(NOW.minus(10, ChronoUnit.DAYS)).build()));

        // C2 ledger: 5000 debit, 8000 credit
        when(customerLedgerEntryRepository.findByTenantIdAndCustomerIdOrderByCreatedAtAscIdAsc(TENANT_ID, 1002L))
                .thenReturn(List.of(
                        CustomerLedgerEntry.builder().id(1102L).entryType("DEBIT").amount(new BigDecimal("5000.00")).createdAt(NOW.minus(25, ChronoUnit.DAYS)).build(),
                        CustomerLedgerEntry.builder().id(1103L).entryType("CREDIT").amount(new BigDecimal("8000.00")).paymentMethod("CASH").createdAt(NOW.minus(15, ChronoUnit.DAYS)).build()
                ));

        // C3 ledger: 5000 debit at 45 days -> days31To60
        when(customerLedgerEntryRepository.findByTenantIdAndCustomerIdOrderByCreatedAtAscIdAsc(TENANT_ID, 1003L))
                .thenReturn(List.of(CustomerLedgerEntry.builder().id(1104L).entryType("DEBIT").amount(new BigDecimal("5000.00")).createdAt(NOW.minus(45, ChronoUnit.DAYS)).build()));

        // C4 ledger: 5000 debit at 75 days -> days61To90
        when(customerLedgerEntryRepository.findByTenantIdAndCustomerIdOrderByCreatedAtAscIdAsc(TENANT_ID, 1004L))
                .thenReturn(List.of(CustomerLedgerEntry.builder().id(1105L).entryType("DEBIT").amount(new BigDecimal("5000.00")).createdAt(NOW.minus(75, ChronoUnit.DAYS)).build()));

        // C5 ledger: 3000 credit
        when(customerLedgerEntryRepository.findByTenantIdAndCustomerIdOrderByCreatedAtAscIdAsc(TENANT_ID, 1005L))
                .thenReturn(List.of(CustomerLedgerEntry.builder().id(1106L).entryType("CREDIT").amount(new BigDecimal("3000.00")).paymentMethod("UPI").createdAt(NOW.minus(10, ChronoUnit.DAYS)).build()));

        CustomerUdhariSummaryDto summary = analyticsService.generateCustomerUdhariSummary(TENANT_ID);

        // 1. Verify Aging Buckets
        assertThat(summary.getAgingCurrent0To30Days()).isEqualByComparingTo("2000.00"); // from C1
        assertThat(summary.getAging31To60Days()).isEqualByComparingTo("5000.00");      // from C3
        assertThat(summary.getAging61To90Days()).isEqualByComparingTo("5000.00");      // from C4
        assertThat(summary.getAgingOver90Days()).isEqualByComparingTo("0.00");

        BigDecimal totalAgingBuckets = summary.getAgingCurrent0To30Days()
                .add(summary.getAging31To60Days())
                .add(summary.getAging61To90Days())
                .add(summary.getAgingOver90Days());
        assertThat(totalAgingBuckets).isEqualByComparingTo("12000.00");

        // 2. Total Advances: C2 (3000) + C5 (3000) = 6000.00
        assertThat(summary.getTotalCustomerAdvance()).isEqualByComparingTo("6000.00");

        // 3. Total Unallocated: C3 (3000)
        assertThat(summary.getAgingUnallocatedBalance()).isEqualByComparingTo("3000.00");

        // 4. Total Reconciliation Discrepancy: C4 (-1500) + C5 (+4000) = +2500.00
        assertThat(summary.getTotalReconciliationDiscrepancy()).isEqualByComparingTo("2500.00");

        // 5. Gross Outstanding Receivables: 14500.00
        assertThat(summary.getTotalOutstandingBalance()).isEqualByComparingTo("14500.00");

        // 6. Net Portfolio Balance: 12000 - 6000 + 3000 + 2500 = 11500.00
        assertThat(summary.getNetPortfolioBalance()).isEqualByComparingTo("11500.00");

        // Cross-check Net Portfolio Balance against SUM(currentBalance)
        BigDecimal sumCustomerBalances = c1.getCurrentBalance()
                .add(c2.getCurrentBalance())
                .add(c3.getCurrentBalance())
                .add(c4.getCurrentBalance())
                .add(c5.getCurrentBalance());
        assertThat(sumCustomerBalances).isEqualByComparingTo("11500.00");
        assertThat(summary.getNetPortfolioBalance()).isEqualByComparingTo(sumCustomerBalances);

        // 7. Verify that no advance was double-deducted, no discrepancy omitted
        BigDecimal formulaReconstructedNet = totalAgingBuckets
                .subtract(summary.getTotalCustomerAdvance())
                .add(summary.getAgingUnallocatedBalance())
                .add(summary.getTotalReconciliationDiscrepancy());
        assertThat(formulaReconstructedNet).isEqualByComparingTo(summary.getNetPortfolioBalance());
    }

    @Test
    @DisplayName("Phase 2.1.4 — Advance Customer with Discrepancy: Reconciles correctly without negative duplication")
    void testCustomerUdhari_Phase214_AdvanceCustomerWithDiscrepancy() {
        // Customer with advance balance -4000, but only 3000 credit in ledger -> discrepancy: -1000
        Customer c = Customer.builder().id(1006L).tenantId(TENANT_ID).name("Advance Discrepancy Cust")
                .currentBalance(new BigDecimal("-4000.00")).creditLimit(new BigDecimal("5000.00")).build();

        when(customerRepository.countCustomersWithOutstandingBalance(TENANT_ID)).thenReturn(0L);
        when(customerRepository.getTotalOutstandingBalance(TENANT_ID)).thenReturn(BigDecimal.ZERO);
        when(customerRepository.findByTenantIdAndCurrentBalanceGreaterThanOrderByCurrentBalanceDesc(eq(TENANT_ID), eq(BigDecimal.ZERO)))
                .thenReturn(List.of());
        when(customerRepository.findByTenantIdAndCurrentBalanceLessThanOrderByCurrentBalanceAsc(eq(TENANT_ID), eq(BigDecimal.ZERO)))
                .thenReturn(List.of(c));

        when(customerLedgerEntryRepository.findByTenantIdAndCustomerIdOrderByCreatedAtAscIdAsc(TENANT_ID, 1006L))
                .thenReturn(List.of(CustomerLedgerEntry.builder().id(1107L).entryType("CREDIT").amount(new BigDecimal("3000.00")).paymentMethod("CASH").createdAt(NOW.minus(10, ChronoUnit.DAYS)).build()));

        CustomerUdhariSummaryDto summary = analyticsService.generateCustomerUdhariSummary(TENANT_ID);
        CustomerAgingDto dto = summary.getTopDebtors().get(0);

        assertThat(dto.getTotalOutstanding()).isEqualByComparingTo("0.00");
        assertThat(dto.getUnappliedAdvance()).isEqualByComparingTo("3000.00");
        assertThat(dto.getUnallocatedBalance()).isEqualByComparingTo("0.00");
        assertThat(dto.getReconciliationDiscrepancy()).isEqualByComparingTo("-1000.00");

        // Identity check: 0 - 3000 + 0 + (-1000) = -4000 == balance
        BigDecimal customerReconstructed = dto.getCurrent0To30()
                .subtract(dto.getUnappliedAdvance())
                .add(dto.getUnallocatedBalance())
                .add(dto.getReconciliationDiscrepancy());
        assertThat(customerReconstructed).isEqualByComparingTo(c.getCurrentBalance());

        assertThat(summary.getTotalOutstandingBalance()).isEqualByComparingTo("0.00");
        assertThat(summary.getTotalCustomerAdvance()).isEqualByComparingTo("3000.00");
        assertThat(summary.getTotalReconciliationDiscrepancy()).isEqualByComparingTo("-1000.00");
        assertThat(summary.getNetPortfolioBalance()).isEqualByComparingTo("-4000.00");
    }

    // =========================================================================
    // COMPARATIVE PERIOD ANALYTICS TESTS (PHASE 5.1)
    // =========================================================================

    @Test
    @DisplayName("Comparison Dates: PREVIOUS_PERIOD abutting window with matching days")
    void testCalculateComparisonDates_PreviousPeriod() {
        ZoneId ist = ZoneId.of("Asia/Kolkata");
        Instant start = LocalDate.of(2026, 11, 1).atStartOfDay(ist).toInstant();
        Instant end = LocalDate.of(2026, 11, 27).atStartOfDay(ist).toInstant(); // 26 days

        Instant[] compDates = analyticsService.calculateComparisonDates(start, end, "PREVIOUS_PERIOD");

        assertThat(compDates).hasSize(2);
        // Previous period of 26 days ending on Nov 1 is Oct 6 to Nov 1
        assertThat(compDates[1]).isEqualTo(start);
        assertThat(compDates[0]).isEqualTo(LocalDate.of(2026, 10, 6).atStartOfDay(ist).toInstant());
    }

    @Test
    @DisplayName("Comparison Dates: PREVIOUS_MONTH with safe month-end day clamping")
    void testCalculateComparisonDates_PreviousMonth_Clamping() {
        ZoneId ist = ZoneId.of("Asia/Kolkata");
        // March 31 to April 1 (1 day)
        Instant start = LocalDate.of(2026, 3, 31).atStartOfDay(ist).toInstant();
        Instant end = LocalDate.of(2026, 4, 1).atStartOfDay(ist).toInstant();

        Instant[] compDates = analyticsService.calculateComparisonDates(start, end, "PREVIOUS_MONTH");

        assertThat(compDates).hasSize(2);
        // March 31 minus 1 month clamps to Feb 28 (2026 is non-leap year)
        assertThat(compDates[0]).isEqualTo(LocalDate.of(2026, 2, 28).atStartOfDay(ist).toInstant());
        assertThat(compDates[1].isAfter(compDates[0])).isTrue();
    }

    @Test
    @DisplayName("Comparison Dates: SAME_PERIOD_LAST_YEAR with leap-year clamping")
    void testCalculateComparisonDates_SamePeriodLastYear_LeapYear() {
        ZoneId ist = ZoneId.of("Asia/Kolkata");
        // Feb 29, 2024 (leap year)
        Instant start = LocalDate.of(2024, 2, 29).atStartOfDay(ist).toInstant();
        Instant end = LocalDate.of(2024, 3, 1).atStartOfDay(ist).toInstant();

        Instant[] compDates = analyticsService.calculateComparisonDates(start, end, "SAME_PERIOD_LAST_YEAR");

        assertThat(compDates).hasSize(2);
        // 2024-02-29 minus 1 year in Java LocalDate clamps to 2023-02-28
        assertThat(compDates[0]).isEqualTo(LocalDate.of(2023, 2, 28).atStartOfDay(ist).toInstant());
        assertThat(compDates[1]).isEqualTo(LocalDate.of(2023, 3, 1).atStartOfDay(ist).toInstant());
    }

    @Test
    @DisplayName("Comparative Metric: Financial delta and growth status matrix")
    void testCalculateComparativeMetric_DeltaMatrix() {
        // 1. Both zero -> NO_CHANGE, 0.00%
        ComparativeMetricDto noChange = analyticsService.calculateComparativeMetric(BigDecimal.ZERO, BigDecimal.ZERO);
        assertThat(noChange.getStatus()).isEqualTo("NO_CHANGE");
        assertThat(noChange.getAbsoluteDelta()).isEqualByComparingTo("0.00");
        assertThat(noChange.getPercentageChange()).isEqualByComparingTo("0.00");

        // 2. Prior zero, Current positive -> NEW_ACTIVITY, null % (not +100%)
        ComparativeMetricDto newActivity = analyticsService.calculateComparativeMetric(new BigDecimal("500.00"), BigDecimal.ZERO);
        assertThat(newActivity.getStatus()).isEqualTo("NEW_ACTIVITY");
        assertThat(newActivity.getAbsoluteDelta()).isEqualByComparingTo("500.00");
        assertThat(newActivity.getPercentageChange()).isNull();

        // 3. Prior positive, Current positive -> AVAILABLE, normal %
        ComparativeMetricDto growth = analyticsService.calculateComparativeMetric(new BigDecimal("1250.00"), new BigDecimal("1000.00"));
        assertThat(growth.getStatus()).isEqualTo("AVAILABLE");
        assertThat(growth.getAbsoluteDelta()).isEqualByComparingTo("250.00");
        assertThat(growth.getPercentageChange()).isEqualByComparingTo("25.00");

        // 4. Prior positive, Current zero -> AVAILABLE, -100.00%
        ComparativeMetricDto fullDrop = analyticsService.calculateComparativeMetric(BigDecimal.ZERO, new BigDecimal("1000.00"));
        assertThat(fullDrop.getStatus()).isEqualTo("AVAILABLE");
        assertThat(fullDrop.getAbsoluteDelta()).isEqualByComparingTo("-1000.00");
        assertThat(fullDrop.getPercentageChange()).isEqualByComparingTo("-100.00");

        // 5. Prior negative (e.g. net billing negative) -> NOT_APPLICABLE, null %
        ComparativeMetricDto negativeBase = analyticsService.calculateComparativeMetric(new BigDecimal("200.00"), new BigDecimal("-500.00"));
        assertThat(negativeBase.getStatus()).isEqualTo("NOT_APPLICABLE");
        assertThat(negativeBase.getAbsoluteDelta()).isEqualByComparingTo("700.00");
        assertThat(negativeBase.getPercentageChange()).isNull();
    }

    @Test
    @DisplayName("Comparative Overview: Generates comparative summary with metrics and dual trends")
    void testGenerateComparativeSalesOverview_Success() {
        ZoneId ist = ZoneId.of("Asia/Kolkata");
        Instant start = LocalDate.of(2026, 11, 1).atStartOfDay(ist).toInstant();
        Instant end = LocalDate.of(2026, 11, 27).atStartOfDay(ist).toInstant();

        // Current period projection mocks
        SalesOverviewProjection currProj = mock(SalesOverviewProjection.class);
        when(currProj.getTotalInvoices()).thenReturn(10L);
        when(currProj.getGrossBillingAmount()).thenReturn(new BigDecimal("15000.00"));
        when(currProj.getPaidAmountTotal()).thenReturn(new BigDecimal("12000.00"));
        when(currProj.getDueAmountTotal()).thenReturn(new BigDecimal("3000.00"));

        ReturnSummaryProjection currReturn = mock(ReturnSummaryProjection.class);
        when(currReturn.getNetRefundAmount()).thenReturn(new BigDecimal("1000.00"));
        when(currReturn.getAdditionalPaymentAmount()).thenReturn(new BigDecimal("200.00"));

        when(saleRepository.aggregateSalesOverview(eq(TENANT_ID), eq(start), eq(end))).thenReturn(currProj);
        when(returnRepository.aggregateReturnSummary(eq(TENANT_ID), eq(start), eq(end))).thenReturn(currReturn);

        // Comparison period projection mocks (Oct 6 to Nov 1)
        SalesOverviewProjection compProj = mock(SalesOverviewProjection.class);
        when(compProj.getTotalInvoices()).thenReturn(8L);
        when(compProj.getGrossBillingAmount()).thenReturn(new BigDecimal("10000.00"));
        when(compProj.getPaidAmountTotal()).thenReturn(new BigDecimal("9000.00"));
        when(compProj.getDueAmountTotal()).thenReturn(new BigDecimal("1000.00"));

        ReturnSummaryProjection compReturn = mock(ReturnSummaryProjection.class);
        when(compReturn.getNetRefundAmount()).thenReturn(new BigDecimal("500.00"));
        when(compReturn.getAdditionalPaymentAmount()).thenReturn(BigDecimal.ZERO);

        Instant compStart = LocalDate.of(2026, 10, 6).atStartOfDay(ist).toInstant();
        Instant compEnd = start;

        when(saleRepository.aggregateSalesOverview(eq(TENANT_ID), eq(compStart), eq(compEnd))).thenReturn(compProj);
        when(returnRepository.aggregateReturnSummary(eq(TENANT_ID), eq(compStart), eq(compEnd))).thenReturn(compReturn);

        ComparativeSalesOverviewDto result = analyticsService.generateComparativeSalesOverview(
                TENANT_ID, start, end, "PREVIOUS_PERIOD"
        );

        assertThat(result).isNotNull();
        assertThat(result.getComparisonMode()).isEqualTo("PREVIOUS_PERIOD");
        assertThat(result.getGrossBilling().getCurrentValue()).isEqualByComparingTo("15000.00");
        assertThat(result.getGrossBilling().getComparisonValue()).isEqualByComparingTo("10000.00");
        assertThat(result.getGrossBilling().getAbsoluteDelta()).isEqualByComparingTo("5000.00");
        assertThat(result.getGrossBilling().getPercentageChange()).isEqualByComparingTo("50.00");
        assertThat(result.getGrossBilling().getStatus()).isEqualTo("AVAILABLE");

        // Net billing: current = 15000 - 1000 + 200 = 14200. comp = 10000 - 500 = 9500.
        // delta = 4700. % = 4700 / 9500 * 100 = 49.47%
        assertThat(result.getNetBillingValue().getCurrentValue()).isEqualByComparingTo("14200.00");
        assertThat(result.getNetBillingValue().getComparisonValue()).isEqualByComparingTo("9500.00");
        assertThat(result.getNetBillingValue().getAbsoluteDelta()).isEqualByComparingTo("4700.00");
        assertThat(result.getNetBillingValue().getPercentageChange()).isEqualByComparingTo("49.47");
        assertThat(result.getNetBillingSemantics()).isEqualTo("TRANSACTION_PERIOD_NET_BILLING_ACTIVITY");
    }

    // =========================================================================
    // STAFF & SALESPERSON PERFORMANCE TESTS (PHASE 5.2)
    // =========================================================================

    @Test
    @DisplayName("Staff Performance: Multi-salesperson aggregation with unassigned and distinct return attributions")
    void testGenerateStaffPerformanceReport_TenantWide() {
        ZoneId ist = ZoneId.of("Asia/Kolkata");
        Instant start = LocalDate.of(2026, 11, 1).atStartOfDay(ist).toInstant();
        Instant end = LocalDate.of(2026, 11, 27).atStartOfDay(ist).toInstant();

        // 1. Mock Sales: Staff 1, Staff 2, and Unassigned (null)
        SalespersonSalesProjection p1 = mock(SalespersonSalesProjection.class);
        when(p1.getStaffId()).thenReturn(101L);
        when(p1.getStaffName()).thenReturn("Rahul Sharma");
        when(p1.getInvoiceCount()).thenReturn(5L);
        when(p1.getGrossBilling()).thenReturn(new BigDecimal("10000.00"));

        SalespersonSalesProjection p2 = mock(SalespersonSalesProjection.class);
        when(p2.getStaffId()).thenReturn(102L);
        when(p2.getStaffName()).thenReturn("Priya Patel");
        when(p2.getInvoiceCount()).thenReturn(3L);
        when(p2.getGrossBilling()).thenReturn(new BigDecimal("6000.00"));

        SalespersonSalesProjection pUnassigned = mock(SalespersonSalesProjection.class);
        when(pUnassigned.getStaffId()).thenReturn(null);
        when(pUnassigned.getStaffName()).thenReturn("System / Unassigned");
        when(pUnassigned.getInvoiceCount()).thenReturn(2L);
        when(pUnassigned.getGrossBilling()).thenReturn(new BigDecimal("2500.00"));

        when(saleRepository.aggregateSalespersonSales(eq(TENANT_ID), isNull(), eq(start), eq(end)))
                .thenReturn(List.of(p1, p2, pUnassigned));

        // 2. Mock Units
        SalespersonUnitsProjection u1 = mock(SalespersonUnitsProjection.class);
        when(u1.getStaffId()).thenReturn(101L);
        when(u1.getUnitsSold()).thenReturn(10L);

        SalespersonUnitsProjection u2 = mock(SalespersonUnitsProjection.class);
        when(u2.getStaffId()).thenReturn(102L);
        when(u2.getUnitsSold()).thenReturn(6L);

        SalespersonUnitsProjection uUnassigned = mock(SalespersonUnitsProjection.class);
        when(uUnassigned.getStaffId()).thenReturn(null);
        when(uUnassigned.getUnitsSold()).thenReturn(2L);

        when(saleRepository.aggregateSalespersonUnits(eq(TENANT_ID), isNull(), eq(start), eq(end)))
                .thenReturn(List.of(u1, u2, uUnassigned));

        // 3. Mock Sales-Origin Returns (products sold by Staff 1 that were returned)
        SalespersonOriginReturnsProjection ret1 = mock(SalespersonOriginReturnsProjection.class);
        when(ret1.getStaffId()).thenReturn(101L);
        when(ret1.getReturnCount()).thenReturn(1L);
        when(ret1.getNetRefundAmount()).thenReturn(new BigDecimal("500.00"));

        when(returnRepository.aggregateSalesOriginReturns(eq(TENANT_ID), isNull(), eq(start), eq(end)))
                .thenReturn(List.of(ret1));

        SalespersonOriginReturnUnitsProjection ru1 = mock(SalespersonOriginReturnUnitsProjection.class);
        when(ru1.getStaffId()).thenReturn(101L);
        when(ru1.getReturnedUnits()).thenReturn(1L);

        when(returnRepository.aggregateSalesOriginReturnUnits(eq(TENANT_ID), isNull(), eq(start), eq(end)))
                .thenReturn(List.of(ru1));

        // 4. Mock Return Workload (Staff 2 processed the return at counter, not Staff 1)
        StaffReturnWorkloadProjection wl2 = mock(StaffReturnWorkloadProjection.class);
        when(wl2.getProcessedById()).thenReturn(102L);
        when(wl2.getProcessedByName()).thenReturn("Priya Patel");
        when(wl2.getProcessedCount()).thenReturn(2L);
        when(wl2.getNetRefundAmount()).thenReturn(new BigDecimal("800.00"));
        when(wl2.getAdditionalPaymentAmount()).thenReturn(new BigDecimal("100.00"));

        when(returnRepository.aggregateStaffReturnWorkload(eq(TENANT_ID), isNull(), eq(start), eq(end)))
                .thenReturn(List.of(wl2));

        User ownerUser = User.builder().id(999L).roles(Set.of(Role.builder().name("ROLE_SHOP_OWNER").build())).build();
        UserPrincipal ownerPrincipal = UserPrincipal.create(ownerUser);

        StaffPerformanceReportDto report = analyticsService.generateStaffPerformanceReport(
                TENANT_ID, start, end, ownerPrincipal
        );

        assertThat(report).isNotNull();
        assertThat(report.getScope()).isEqualTo("TENANT_WIDE");
        assertThat(report.getTotalAttributedSales()).isEqualByComparingTo("18500.00");
        assertThat(report.getTotalCompletedInvoices()).isEqualTo(10L);
        assertThat(report.getTotalUnitsSold()).isEqualTo(18L);
        assertThat(report.getActiveSalespersonCount()).isEqualTo(3);
        assertThat(report.getTopPerformerName()).isEqualTo("Rahul Sharma");
        assertThat(report.getTopPerformerBilling()).isEqualByComparingTo("10000.00");
        assertThat(report.getSalespersons()).hasSize(3);

        // Verify Staff 1: Sold product, had 1 origin return, but 0 return processing workload
        SalespersonPerformanceDto staff1Dto = report.getSalespersons().stream()
                .filter(s -> Long.valueOf(101L).equals(s.getStaffId()))
                .findFirst().orElseThrow();
        assertThat(staff1Dto.getStaffName()).isEqualTo("Rahul Sharma");
        assertThat(staff1Dto.getAttributionType()).isEqualTo("ASSIGNED");
        assertThat(staff1Dto.getCompletedInvoices()).isEqualTo(5L);
        assertThat(staff1Dto.getGrossBilling()).isEqualByComparingTo("10000.00");
        assertThat(staff1Dto.getUnitsSold()).isEqualTo(10L);
        assertThat(staff1Dto.getAverageOrderValue()).isEqualByComparingTo("2000.00");
        assertThat(staff1Dto.getOriginReturnCount()).isEqualTo(1L);
        assertThat(staff1Dto.getOriginReturnedUnits()).isEqualTo(1L);
        assertThat(staff1Dto.getReturnRateUnits()).isEqualByComparingTo("10.00"); // 1/10 * 100
        assertThat(staff1Dto.getReturnRateStatus()).isEqualTo("AVAILABLE");
        assertThat(staff1Dto.getProcessedReturnCount()).isEqualTo(0L); // Did not process returns

        // Verify Staff 2: Processed returns at counter (workload), but 0 origin returns on her own sales
        SalespersonPerformanceDto staff2Dto = report.getSalespersons().stream()
                .filter(s -> Long.valueOf(102L).equals(s.getStaffId()))
                .findFirst().orElseThrow();
        assertThat(staff2Dto.getOriginReturnCount()).isEqualTo(0L);
        assertThat(staff2Dto.getProcessedReturnCount()).isEqualTo(2L);
        assertThat(staff2Dto.getProcessedRefundAmount()).isEqualByComparingTo("800.00");
        assertThat(staff2Dto.getProcessedExchangeAdditions()).isEqualByComparingTo("100.00");

        // Verify Unassigned: staffId is null, attributionType is UNASSIGNED
        SalespersonPerformanceDto unassignedDto = report.getSalespersons().stream()
                .filter(s -> s.getStaffId() == null)
                .findFirst().orElseThrow();
        assertThat(unassignedDto.getStaffName()).isEqualTo("System / Unassigned");
        assertThat(unassignedDto.getAttributionType()).isEqualTo("UNASSIGNED");
        assertThat(unassignedDto.getCompletedInvoices()).isEqualTo(2L);
        assertThat(unassignedDto.getGrossBilling()).isEqualByComparingTo("2500.00");
    }

    @Test
    @DisplayName("Staff Performance: Staff self-view restricts to own row and masks shop-wide leaderboard")
    void testGenerateStaffPerformanceReport_StaffSelfView() {
        ZoneId ist = ZoneId.of("Asia/Kolkata");
        Instant start = LocalDate.of(2026, 11, 1).atStartOfDay(ist).toInstant();
        Instant end = LocalDate.of(2026, 11, 27).atStartOfDay(ist).toInstant();

        Long staffId = 101L;
        User staffUser = User.builder().id(staffId).roles(Set.of(Role.builder().name("ROLE_STAFF").build())).build();
        UserPrincipal staffPrincipal = UserPrincipal.create(staffUser);

        // Staff permission allows viewing sales
        StaffReportPermission perm = StaffReportPermission.builder()
                .tenantId(TENANT_ID)
                .userId(staffId)
                .canViewSales(true)
                .build();
        when(permissionRepository.findByTenantIdAndUserId(TENANT_ID, staffId)).thenReturn(Optional.of(perm));

        SalespersonSalesProjection p1 = mock(SalespersonSalesProjection.class);
        when(p1.getStaffId()).thenReturn(staffId);
        when(p1.getStaffName()).thenReturn("Rahul Sharma");
        when(p1.getInvoiceCount()).thenReturn(5L);
        when(p1.getGrossBilling()).thenReturn(new BigDecimal("10000.00"));

        when(saleRepository.aggregateSalespersonSales(eq(TENANT_ID), eq(staffId), eq(start), eq(end)))
                .thenReturn(List.of(p1));
        when(saleRepository.aggregateSalespersonUnits(eq(TENANT_ID), eq(staffId), eq(start), eq(end)))
                .thenReturn(List.of());
        when(returnRepository.aggregateSalesOriginReturns(eq(TENANT_ID), eq(staffId), eq(start), eq(end)))
                .thenReturn(List.of());
        when(returnRepository.aggregateSalesOriginReturnUnits(eq(TENANT_ID), eq(staffId), eq(start), eq(end)))
                .thenReturn(List.of());
        when(returnRepository.aggregateStaffReturnWorkload(eq(TENANT_ID), eq(staffId), eq(start), eq(end)))
                .thenReturn(List.of());

        StaffPerformanceReportDto report = analyticsService.generateStaffPerformanceReport(
                TENANT_ID, start, end, staffPrincipal
        );

        assertThat(report).isNotNull();
        assertThat(report.getScope()).isEqualTo("STAFF_SELF");
        assertThat(report.getSalespersons()).hasSize(1);
        assertThat(report.getSalespersons().get(0).getStaffId()).isEqualTo(staffId);
        // Leaderboard fields must be masked for staff
        assertThat(report.getTopPerformerName()).isNull();
        assertThat(report.getTopPerformerBilling()).isNull();
    }

    @Test
    @DisplayName("Staff Performance: Staff without canViewSales permission is forbidden")
    void testGenerateStaffPerformanceReport_StaffAccessDenied() {
        Long staffId = 101L;
        User staffUser = User.builder().id(staffId).roles(Set.of(Role.builder().name("ROLE_STAFF").build())).build();
        UserPrincipal staffPrincipal = UserPrincipal.create(staffUser);

        when(permissionRepository.findByTenantIdAndUserId(TENANT_ID, staffId)).thenReturn(Optional.empty());

        org.junit.jupiter.api.Assertions.assertThrows(
                org.springframework.security.access.AccessDeniedException.class,
                () -> analyticsService.generateStaffPerformanceReport(TENANT_ID, null, null, staffPrincipal)
        );
    }

    @Test
    @DisplayName("Phase 5.3: Brand and Category Contribution - Success with rankings, shares, and fallbacks")
    void testGenerateBrandCategoryContribution_Success() {
        Instant start = Instant.parse("2026-11-01T00:00:00Z");
        Instant end = Instant.parse("2026-12-01T00:00:00Z");

        // 1. Mock Brand Projections (Nike: 80,000, Puma: 40,000, Unbranded: 20,000 -> Total Net: 140,000)
        BrandContributionProjection b1 = mock(BrandContributionProjection.class);
        when(b1.getBrandId()).thenReturn(1L);
        when(b1.getBrandName()).thenReturn("Nike");
        when(b1.getGrossSalesAmount()).thenReturn(new BigDecimal("90000.00"));
        when(b1.getDiscountAmount()).thenReturn(new BigDecimal("10000.00"));
        when(b1.getNetItemSalesAmount()).thenReturn(new BigDecimal("80000.00"));
        when(b1.getUnitsSold()).thenReturn(50L);
        when(b1.getInvoiceCount()).thenReturn(20L);

        BrandContributionProjection b2 = mock(BrandContributionProjection.class);
        when(b2.getBrandId()).thenReturn(2L);
        when(b2.getBrandName()).thenReturn("Puma");
        when(b2.getGrossSalesAmount()).thenReturn(new BigDecimal("45000.00"));
        when(b2.getDiscountAmount()).thenReturn(new BigDecimal("5000.00"));
        when(b2.getNetItemSalesAmount()).thenReturn(new BigDecimal("40000.00"));
        when(b2.getUnitsSold()).thenReturn(30L);
        when(b2.getInvoiceCount()).thenReturn(15L);

        BrandContributionProjection bUnbranded = mock(BrandContributionProjection.class);
        when(bUnbranded.getBrandId()).thenReturn(null);
        when(bUnbranded.getBrandName()).thenReturn("Unbranded");
        when(bUnbranded.getGrossSalesAmount()).thenReturn(new BigDecimal("20000.00"));
        when(bUnbranded.getDiscountAmount()).thenReturn(BigDecimal.ZERO);
        when(bUnbranded.getNetItemSalesAmount()).thenReturn(new BigDecimal("20000.00"));
        when(bUnbranded.getUnitsSold()).thenReturn(20L);
        when(bUnbranded.getInvoiceCount()).thenReturn(10L);

        when(saleItemRepository.aggregateBrandContribution(TENANT_ID, start, end))
                .thenReturn(List.of(b1, b2, bUnbranded));

        // 2. Mock Category Projections (Sneakers: 100,000, General: 40,000)
        CategoryContributionProjection c1 = mock(CategoryContributionProjection.class);
        when(c1.getCategoryId()).thenReturn(10L);
        when(c1.getCategoryName()).thenReturn("Sneakers");
        when(c1.getGrossSalesAmount()).thenReturn(new BigDecimal("110000.00"));
        when(c1.getDiscountAmount()).thenReturn(new BigDecimal("10000.00"));
        when(c1.getNetItemSalesAmount()).thenReturn(new BigDecimal("100000.00"));
        when(c1.getUnitsSold()).thenReturn(70L);
        when(c1.getInvoiceCount()).thenReturn(30L);

        CategoryContributionProjection cGeneral = mock(CategoryContributionProjection.class);
        when(cGeneral.getCategoryId()).thenReturn(null);
        when(cGeneral.getCategoryName()).thenReturn("General");
        when(cGeneral.getGrossSalesAmount()).thenReturn(new BigDecimal("45000.00"));
        when(cGeneral.getDiscountAmount()).thenReturn(new BigDecimal("5000.00"));
        when(cGeneral.getNetItemSalesAmount()).thenReturn(new BigDecimal("40000.00"));
        when(cGeneral.getUnitsSold()).thenReturn(30L);
        when(cGeneral.getInvoiceCount()).thenReturn(15L);

        when(saleItemRepository.aggregateCategoryContribution(TENANT_ID, start, end))
                .thenReturn(List.of(c1, cGeneral));

        // 3. Mock Articles
        ArticleContributionProjection a1 = mock(ArticleContributionProjection.class);
        when(a1.getProductId()).thenReturn(501L);
        when(a1.getArticleNumber()).thenReturn("NK-AIR");
        when(a1.getProductName()).thenReturn("Nike Air");
        when(a1.getBrandId()).thenReturn(1L);
        when(a1.getBrandName()).thenReturn("Nike");
        when(a1.getCategoryId()).thenReturn(10L);
        when(a1.getCategoryName()).thenReturn("Sneakers");
        when(a1.getUnitsSold()).thenReturn(30L);
        when(a1.getGrossSalesAmount()).thenReturn(new BigDecimal("55000.00"));
        when(a1.getDiscountAmount()).thenReturn(new BigDecimal("5000.00"));
        when(a1.getNetItemSalesAmount()).thenReturn(new BigDecimal("50000.00"));
        when(a1.getInvoiceCount()).thenReturn(15L);

        when(saleItemRepository.aggregateArticleContribution(TENANT_ID, start, end))
                .thenReturn(List.of(a1));

        // 4. Mock Returns
        BrandReturnProjection br1 = mock(BrandReturnProjection.class);
        when(br1.getBrandId()).thenReturn(1L);
        when(br1.getBrandName()).thenReturn("Nike");
        when(br1.getUnitsReturned()).thenReturn(2L);
        when(br1.getRefundAmount()).thenReturn(new BigDecimal("3000.00"));
        when(returnItemRepository.aggregateBrandReturns(TENANT_ID, start, end)).thenReturn(List.of(br1));

        CategoryReturnProjection cr1 = mock(CategoryReturnProjection.class);
        when(cr1.getCategoryId()).thenReturn(10L);
        when(cr1.getCategoryName()).thenReturn("Sneakers");
        when(cr1.getUnitsReturned()).thenReturn(2L);
        when(cr1.getRefundAmount()).thenReturn(new BigDecimal("3000.00"));
        when(returnItemRepository.aggregateCategoryReturns(TENANT_ID, start, end)).thenReturn(List.of(cr1));

        ArticleReturnProjection ar1 = mock(ArticleReturnProjection.class);
        when(ar1.getProductId()).thenReturn(501L);
        when(ar1.getUnitsReturned()).thenReturn(1L);
        when(ar1.getRefundAmount()).thenReturn(new BigDecimal("1500.00"));
        when(returnItemRepository.aggregateArticleReturns(TENANT_ID, start, end)).thenReturn(List.of(ar1));

        // 4b. Mock Exchange Projections
        BrandExchangeProjection be1 = mock(BrandExchangeProjection.class);
        when(be1.getBrandId()).thenReturn(1L);
        when(be1.getBrandName()).thenReturn("Nike");
        when(be1.getReplacementUnits()).thenReturn(3L);
        when(be1.getReplacementValue()).thenReturn(new BigDecimal("7500.00"));
        when(exchangeItemRepository.aggregateBrandExchanges(TENANT_ID, start, end)).thenReturn(List.of(be1));

        CategoryExchangeProjection ce1 = mock(CategoryExchangeProjection.class);
        when(ce1.getCategoryId()).thenReturn(10L);
        when(ce1.getCategoryName()).thenReturn("Sneakers");
        when(ce1.getReplacementUnits()).thenReturn(3L);
        when(ce1.getReplacementValue()).thenReturn(new BigDecimal("7500.00"));
        when(exchangeItemRepository.aggregateCategoryExchanges(TENANT_ID, start, end)).thenReturn(List.of(ce1));

        // 5. Mock Overview for invoices count
        SalesOverviewProjection overview = mock(SalesOverviewProjection.class);
        when(overview.getTotalInvoices()).thenReturn(40L);
        when(saleRepository.aggregateSalesOverview(TENANT_ID, start, end)).thenReturn(overview);

        // Execute service
        BrandCategoryContributionDto result = analyticsService.generateBrandCategoryContribution(TENANT_ID, start, end);

        assertThat(result).isNotNull();
        assertThat(result.getMetricSemantics()).isEqualTo("POS_DIRECT_SALES_WITH_SEPARATE_RETURNS_AND_EXCHANGES");
        assertThat(result.getTotalGrossSales()).isEqualByComparingTo("155000.00");
        assertThat(result.getTotalDiscountAmount()).isEqualByComparingTo("15000.00");
        assertThat(result.getTotalNetSales()).isEqualByComparingTo("140000.00");
        assertThat(result.getTotalUnitsSold()).isEqualTo(100L);
        assertThat(result.getTotalInvoices()).isEqualTo(40L);
        assertThat(result.getRevenueShareStatus()).isEqualTo("AVAILABLE");
        assertThat(result.getUnitShareStatus()).isEqualTo("AVAILABLE");

        // Verify Brands
        assertThat(result.getBrands()).hasSize(3);
        BrandContributionDto nikeDto = result.getBrands().get(0);
        assertThat(nikeDto.getBrandName()).isEqualTo("Nike");
        // Nike Net = 80,000 / 140,000 = 57.14%
        assertThat(nikeDto.getRevenueSharePercentage()).isEqualByComparingTo("57.14");
        // Nike Units = 50 / 100 = 50.00%
        assertThat(nikeDto.getUnitSharePercentage()).isEqualByComparingTo("50.00");
        assertThat(nikeDto.getReturnedUnits()).isEqualTo(2L);
        assertThat(nikeDto.getReturnedRefundAmount()).isEqualByComparingTo("3000.00");
        assertThat(nikeDto.getReplacementUnits()).isEqualTo(3L);
        assertThat(nikeDto.getReplacementValue()).isEqualByComparingTo("7500.00");
        assertThat(nikeDto.getTopArticles()).hasSize(1);
        assertThat(nikeDto.getTopArticles().get(0).getArticleNumber()).isEqualTo("NK-AIR");

        // Verify Unbranded fallback
        BrandContributionDto unbrandedDto = result.getBrands().get(2);
        assertThat(unbrandedDto.getBrandId()).isNull();
        assertThat(unbrandedDto.getBrandName()).isEqualTo("Unbranded");
        assertThat(unbrandedDto.getNetItemSalesAmount()).isEqualByComparingTo("20000.00");
        // 20,000 / 140,000 = 14.29%
        assertThat(unbrandedDto.getRevenueSharePercentage()).isEqualByComparingTo("14.29");

        // Verify Categories
        assertThat(result.getCategories()).hasSize(2);
        CategoryContributionDto catDto = result.getCategories().get(0);
        assertThat(catDto.getCategoryName()).isEqualTo("Sneakers");
        // 100,000 / 140,000 = 71.43%
        assertThat(catDto.getRevenueSharePercentage()).isEqualByComparingTo("71.43");
        // 70 / 100 = 70.00%
        assertThat(catDto.getUnitSharePercentage()).isEqualByComparingTo("70.00");
        assertThat(catDto.getReplacementUnits()).isEqualTo(3L);
        assertThat(catDto.getReplacementValue()).isEqualByComparingTo("7500.00");

        // Verify General fallback
        CategoryContributionDto genDto = result.getCategories().get(1);
        assertThat(genDto.getCategoryId()).isNull();
        assertThat(genDto.getCategoryName()).isEqualTo("General");
        assertThat(genDto.getNetItemSalesAmount()).isEqualByComparingTo("40000.00");
        // 40,000 / 140,000 = 28.57%
        assertThat(genDto.getRevenueSharePercentage()).isEqualByComparingTo("28.57");
    }

    @Test
    @DisplayName("Phase 5.3: Brand and Category Contribution - Zero Denominator returns safe status and null shares")
    void testGenerateBrandCategoryContribution_ZeroDenominator() {
        when(saleItemRepository.aggregateBrandContribution(anyString(), any(), any())).thenReturn(List.of());
        when(saleItemRepository.aggregateCategoryContribution(anyString(), any(), any())).thenReturn(List.of());
        when(saleItemRepository.aggregateArticleContribution(anyString(), any(), any())).thenReturn(List.of());
        when(returnItemRepository.aggregateBrandReturns(anyString(), any(), any())).thenReturn(List.of());
        when(returnItemRepository.aggregateCategoryReturns(anyString(), any(), any())).thenReturn(List.of());
        when(returnItemRepository.aggregateArticleReturns(anyString(), any(), any())).thenReturn(List.of());

        BrandCategoryContributionDto result = analyticsService.generateBrandCategoryContribution(TENANT_ID, null, null);

        assertThat(result).isNotNull();
        assertThat(result.getTotalNetSales()).isEqualByComparingTo("0");
        assertThat(result.getTotalUnitsSold()).isEqualTo(0L);
        assertThat(result.getRevenueShareStatus()).isEqualTo("ZERO_DENOMINATOR");
        assertThat(result.getUnitShareStatus()).isEqualTo("ZERO_DENOMINATOR");
        assertThat(result.getBrands()).isEmpty();
        assertThat(result.getCategories()).isEmpty();
    }

    @Test
    @DisplayName("Phase 5.3: Item-Level Discount Audit - Net Item Sales equals Gross minus Discount")
    void testGenerateBrandCategoryContribution_ItemDiscountAudit() {
        BrandContributionProjection b1 = mock(BrandContributionProjection.class);
        when(b1.getBrandId()).thenReturn(1L);
        when(b1.getBrandName()).thenReturn("Bata");
        when(b1.getGrossSalesAmount()).thenReturn(new BigDecimal("10000.00"));
        when(b1.getDiscountAmount()).thenReturn(new BigDecimal("1500.00"));
        when(b1.getNetItemSalesAmount()).thenReturn(new BigDecimal("8500.00"));
        when(b1.getUnitsSold()).thenReturn(10L);
        when(b1.getInvoiceCount()).thenReturn(5L);

        when(saleItemRepository.aggregateBrandContribution(anyString(), any(), any())).thenReturn(List.of(b1));
        when(saleItemRepository.aggregateCategoryContribution(anyString(), any(), any())).thenReturn(List.of());
        when(saleItemRepository.aggregateArticleContribution(anyString(), any(), any())).thenReturn(List.of());
        when(returnItemRepository.aggregateBrandReturns(anyString(), any(), any())).thenReturn(List.of());
        when(returnItemRepository.aggregateCategoryReturns(anyString(), any(), any())).thenReturn(List.of());
        when(returnItemRepository.aggregateArticleReturns(anyString(), any(), any())).thenReturn(List.of());

        BrandCategoryContributionDto result = analyticsService.generateBrandCategoryContribution(TENANT_ID, null, null);

        assertThat(result.getTotalGrossSales()).isEqualByComparingTo("10000.00");
        assertThat(result.getTotalDiscountAmount()).isEqualByComparingTo("1500.00");
        assertThat(result.getTotalNetSales()).isEqualByComparingTo("8500.00");
        // Verifying exact mathematical identity: Gross - Discount == Net
        assertThat(result.getTotalGrossSales().subtract(result.getTotalDiscountAmount()))
                .isEqualByComparingTo(result.getTotalNetSales());
    }
}
