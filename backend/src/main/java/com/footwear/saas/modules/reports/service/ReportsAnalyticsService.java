package com.footwear.saas.modules.reports.service;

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
import com.footwear.saas.modules.reports.entity.StaffReportPermission;
import com.footwear.saas.modules.reports.repository.StaffReportPermissionRepository;
import com.footwear.saas.modules.reports.repository.projection.*;
import com.footwear.saas.modules.returns.entity.ProductReturn;
import com.footwear.saas.modules.returns.repository.ExchangeItemRepository;
import com.footwear.saas.modules.returns.repository.ProductReturnRepository;
import com.footwear.saas.modules.returns.repository.ReturnItemRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ReportsAnalyticsService {

    private static final Logger log = LoggerFactory.getLogger(ReportsAnalyticsService.class);
    private static final ZoneId ASIA_KOLKATA = ZoneId.of("Asia/Kolkata");
    private static final Locale INDIA_LOCALE = new Locale("en", "IN");

    private final SaleRepository saleRepository;
    private final SaleItemRepository saleItemRepository;
    private final SalePaymentRepository salePaymentRepository;
    private final ProductRepository productRepository;
    private final ProductVariantRepository variantRepository;
    private final InventoryRepository inventoryRepository;
    private final ProductReturnRepository returnRepository;
    private final ReturnItemRepository returnItemRepository;
    private final ExchangeItemRepository exchangeItemRepository;
    private final CustomerRepository customerRepository;
    private final CustomerPaymentRepository customerPaymentRepository;
    private final CustomerLedgerEntryRepository customerLedgerEntryRepository;
    private final StaffReportPermissionRepository permissionRepository;
    private final GstSettingsService gstSettingsService;
    private final GstReportService gstReportService;
    private final Clock clock;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.footwear.saas.modules.purchase.repository.PurchaseOrderRepository purchaseOrderRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.footwear.saas.modules.purchase.repository.GoodsReceiptNoteRepository grnRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.footwear.saas.modules.expense.repository.StoreExpenseRepository storeExpenseRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.footwear.saas.modules.purchase.repository.SupplierRepository supplierRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.footwear.saas.modules.purchase.repository.SupplierLedgerEntryRepository supplierLedgerEntryRepository;

    public ReportsAnalyticsService(
            SaleRepository saleRepository,
            SaleItemRepository saleItemRepository,
            SalePaymentRepository salePaymentRepository,
            ProductRepository productRepository,
            ProductVariantRepository variantRepository,
            InventoryRepository inventoryRepository,
            ProductReturnRepository returnRepository,
            ReturnItemRepository returnItemRepository,
            ExchangeItemRepository exchangeItemRepository,
            CustomerRepository customerRepository,
            CustomerPaymentRepository customerPaymentRepository,
            CustomerLedgerEntryRepository customerLedgerEntryRepository,
            StaffReportPermissionRepository permissionRepository,
            GstSettingsService gstSettingsService,
            GstReportService gstReportService,
            Clock clock
    ) {
        this.saleRepository = saleRepository;
        this.saleItemRepository = saleItemRepository;
        this.salePaymentRepository = salePaymentRepository;
        this.productRepository = productRepository;
        this.variantRepository = variantRepository;
        this.inventoryRepository = inventoryRepository;
        this.returnRepository = returnRepository;
        this.returnItemRepository = returnItemRepository;
        this.exchangeItemRepository = exchangeItemRepository;
        this.customerRepository = customerRepository;
        this.customerPaymentRepository = customerPaymentRepository;
        this.customerLedgerEntryRepository = customerLedgerEntryRepository;
        this.permissionRepository = permissionRepository;
        this.gstSettingsService = gstSettingsService;
        this.gstReportService = gstReportService;
        this.clock = clock;
    }

    // =========================================================================
    // 1. CORE SALES OVERVIEW & KPIS
    // =========================================================================

    public void validateSalesAccess(String tenantId, UserPrincipal principal) {
        if (principal != null && principal.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_STAFF"))) {
            StaffReportPermission perm = permissionRepository.findByTenantIdAndUserId(tenantId, principal.getId()).orElse(null);
            if (perm == null || !Boolean.TRUE.equals(perm.getCanViewSales())) {
                throw new org.springframework.security.access.AccessDeniedException("Staff does not have permission to view sales reports");
            }
        }
    }

    @Transactional(readOnly = true)
    public SalesOverviewDto generateSalesOverview(String tenantId, Instant start, Instant end) {
        return generateSalesOverview(tenantId, start, end, null);
    }

    @Transactional(readOnly = true)
    public SalesOverviewDto generateSalesOverview(String tenantId, Instant start, Instant end, Long locationId) {
        SalesOverviewProjection salesProj = locationId != null
                ? saleRepository.aggregateSalesOverviewByLocation(tenantId, locationId, start, end)
                : saleRepository.aggregateSalesOverview(tenantId, start, end);
        ReturnSummaryProjection returnProj = locationId != null
                ? returnRepository.aggregateReturnSummaryByLocation(tenantId, locationId, start, end)
                : returnRepository.aggregateReturnSummary(tenantId, start, end);

        long invoiceCount = salesProj != null && salesProj.getTotalInvoices() != null ? salesProj.getTotalInvoices() : 0L;
        BigDecimal grossBilling = salesProj != null && salesProj.getGrossBillingAmount() != null ? salesProj.getGrossBillingAmount() : BigDecimal.ZERO;
        BigDecimal taxableValue = salesProj != null && salesProj.getTaxableSalesValue() != null ? salesProj.getTaxableSalesValue() : BigDecimal.ZERO;
        BigDecimal discountTotal = salesProj != null && salesProj.getDiscountTotal() != null ? salesProj.getDiscountTotal() : BigDecimal.ZERO;
        BigDecimal outputTax = salesProj != null && salesProj.getOutputTaxTotal() != null ? salesProj.getOutputTaxTotal() : BigDecimal.ZERO;
        BigDecimal paidAmount = salesProj != null && salesProj.getPaidAmountTotal() != null ? salesProj.getPaidAmountTotal() : BigDecimal.ZERO;
        BigDecimal dueAmount = salesProj != null && salesProj.getDueAmountTotal() != null ? salesProj.getDueAmountTotal() : BigDecimal.ZERO;

        BigDecimal refundsDisbursed = returnProj != null && returnProj.getNetRefundAmount() != null ? returnProj.getNetRefundAmount() : BigDecimal.ZERO;
        BigDecimal exchangeAdditions = returnProj != null && returnProj.getAdditionalPaymentAmount() != null ? returnProj.getAdditionalPaymentAmount() : BigDecimal.ZERO;

        BigDecimal netBilling = grossBilling.subtract(refundsDisbursed).add(exchangeAdditions);
        BigDecimal aov = invoiceCount > 0
                ? grossBilling.divide(BigDecimal.valueOf(invoiceCount), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        BigDecimal totalCogs = locationId != null
                ? saleItemRepository.sumCogsByLocation(tenantId, locationId, start, end)
                : saleItemRepository.sumCogs(tenantId, start, end);
        if (totalCogs == null) totalCogs = BigDecimal.ZERO;

        java.time.LocalDate expStart = start != null ? start.atZone(java.time.ZoneId.of("Asia/Kolkata")).toLocalDate() : null;
        java.time.LocalDate expEnd = end != null ? end.atZone(java.time.ZoneId.of("Asia/Kolkata")).toLocalDate() : null;
        BigDecimal totalExpenses = BigDecimal.ZERO;
        if (storeExpenseRepository != null) {
            BigDecimal exp = locationId != null
                    ? storeExpenseRepository.sumExpensesByLocation(tenantId, locationId, expStart, expEnd)
                    : storeExpenseRepository.sumExpenses(tenantId, expStart, expEnd);
            if (exp != null) totalExpenses = exp;
        }

        boolean hasCogs = totalCogs.compareTo(BigDecimal.ZERO) > 0;
        boolean hasProfitData = hasCogs || totalExpenses.compareTo(BigDecimal.ZERO) > 0;
        BigDecimal grossProfit = netBilling.subtract(outputTax).subtract(totalCogs);
        BigDecimal netProfit = grossProfit.subtract(totalExpenses);

        return SalesOverviewDto.builder()
                .tenantId(tenantId)
                .periodStart(start)
                .periodEnd(end)
                .totalInvoices(invoiceCount)
                .grossBillingAmount(grossBilling)
                .taxableSalesValue(taxableValue)
                .discountTotal(discountTotal)
                .outputTaxTotal(outputTax)
                .totalRefunds(refundsDisbursed)
                .additionalExchangesReceived(exchangeAdditions)
                .netBillingValue(netBilling)
                .actualCollections(paidAmount)
                .outstandingDueAmount(dueAmount)
                .averageInvoiceValue(aov)
                .totalCogs(hasCogs ? totalCogs : BigDecimal.ZERO)
                .grossProfit(hasProfitData ? grossProfit : BigDecimal.ZERO)
                .totalExpenses(totalExpenses)
                .netProfit(hasProfitData ? netProfit : BigDecimal.ZERO)
                .cogsStatus(hasCogs ? "AVAILABLE" : "UNSUPPORTED_DATA_GAP")
                .cogsMessage(hasCogs ? "Computed from immutable sale_items.unit_cost_snapshot (weighted-average GRN cost)." : "Purchase cost is not tracked in the current database schema.")
                .profitStatus(hasProfitData ? "AVAILABLE" : "UNSUPPORTED_DATA_GAP")
                .profitMessage(hasProfitData ? "Net Profit = (Net Billing - Output GST - COGS) - Store Expenses." : "Cost of Goods Sold and Store Expenses are not tracked; profit cannot be calculated.")
                .build();
    }

    @Transactional(readOnly = true)
    public List<SalesTrendItemDto> generateSalesTrend(String tenantId, Instant start, Instant end) {
        return generateSalesTrend(tenantId, start, end, null);
    }

    @Transactional(readOnly = true)
    public List<SalesTrendItemDto> generateSalesTrend(String tenantId, Instant start, Instant end, Long locationId) {
        List<SalesTrendProjection> projections = locationId != null
                ? saleRepository.aggregateDailyTrendByLocation(tenantId, locationId, start, end)
                : saleRepository.aggregateDailyTrend(tenantId, start, end);
        List<SalesTrendItemDto> list = new ArrayList<>();
        for (SalesTrendProjection p : projections) {
            list.add(SalesTrendItemDto.builder()
                    .periodBucket(p.getPeriodBucket())
                    .invoiceCount(p.getInvoiceCount())
                    .grossBilling(p.getGrossBilling())
                    .taxableAmount(BigDecimal.ZERO)
                    .taxAmount(BigDecimal.ZERO)
                    .paidAmount(p.getPaidAmount())
                    .dueAmount(p.getDueAmount())
                    .build());
        }
        return list;
    }

    // =========================================================================
    // 1.1 COMPARATIVE PERIOD ANALYTICS (PHASE 5.1)
    // =========================================================================

    public Instant[] calculateComparisonDates(Instant start, Instant end, String mode) {
        Instant s = start;
        Instant e = end;
        if (s == null || e == null) {
            Instant now = clock != null ? clock.instant() : Instant.now();
            ZonedDateTime nowIst = now.atZone(ASIA_KOLKATA);
            if (e == null) {
                e = nowIst.toLocalDate().plusDays(1).atStartOfDay(ASIA_KOLKATA).toInstant();
            }
            if (s == null) {
                s = nowIst.toLocalDate().atStartOfDay(ASIA_KOLKATA).toInstant();
            }
        }

        ZonedDateTime startZdt = s.atZone(ASIA_KOLKATA);
        ZonedDateTime endZdt = e.atZone(ASIA_KOLKATA);
        LocalDate sDate = startZdt.toLocalDate();
        LocalDate eDate = endZdt.toLocalDate();
        long days = ChronoUnit.DAYS.between(sDate, eDate);
        if (days <= 0) {
            days = 1;
        }

        String comparisonMode = (mode != null && !mode.isBlank()) ? mode.trim().toUpperCase() : "PREVIOUS_PERIOD";
        Instant compStart;
        Instant compEnd;

        switch (comparisonMode) {
            case "PREVIOUS_MONTH":
                LocalDate prevMonthStart = sDate.minusMonths(1);
                LocalDate prevMonthEnd = eDate.minusMonths(1);
                if (!prevMonthEnd.isAfter(prevMonthStart)) {
                    prevMonthEnd = prevMonthStart.plusDays(days);
                }
                compStart = prevMonthStart.atTime(startZdt.toLocalTime()).atZone(ASIA_KOLKATA).toInstant();
                compEnd = prevMonthEnd.atTime(endZdt.toLocalTime()).atZone(ASIA_KOLKATA).toInstant();
                break;

            case "SAME_PERIOD_LAST_YEAR":
                LocalDate prevYearStart = sDate.minusYears(1);
                LocalDate prevYearEnd = eDate.minusYears(1);
                if (!prevYearEnd.isAfter(prevYearStart)) {
                    prevYearEnd = prevYearStart.plusDays(days);
                }
                compStart = prevYearStart.atTime(startZdt.toLocalTime()).atZone(ASIA_KOLKATA).toInstant();
                compEnd = prevYearEnd.atTime(endZdt.toLocalTime()).atZone(ASIA_KOLKATA).toInstant();
                break;

            case "PREVIOUS_PERIOD":
            default:
                LocalDate prevPeriodStart = sDate.minusDays(days);
                LocalDate prevPeriodEnd = sDate;
                compStart = prevPeriodStart.atTime(startZdt.toLocalTime()).atZone(ASIA_KOLKATA).toInstant();
                compEnd = prevPeriodEnd.atTime(startZdt.toLocalTime()).atZone(ASIA_KOLKATA).toInstant();
                break;
        }

        return new Instant[]{compStart, compEnd};
    }

    public ComparativeMetricDto calculateComparativeMetric(BigDecimal current, BigDecimal comparison) {
        BigDecimal curr = current != null ? current : BigDecimal.ZERO;
        BigDecimal comp = comparison != null ? comparison : BigDecimal.ZERO;
        BigDecimal absoluteDelta = curr.subtract(comp);
        BigDecimal percentageChange = null;
        String status;

        if (comp.compareTo(BigDecimal.ZERO) == 0 && curr.compareTo(BigDecimal.ZERO) == 0) {
            status = "NO_CHANGE";
            percentageChange = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        } else if (comp.compareTo(BigDecimal.ZERO) == 0 && curr.compareTo(BigDecimal.ZERO) > 0) {
            status = "NEW_ACTIVITY";
            percentageChange = null;
        } else if (comp.compareTo(BigDecimal.ZERO) > 0) {
            status = "AVAILABLE";
            percentageChange = absoluteDelta
                    .divide(comp, 4, RoundingMode.HALF_UP)
                    .multiply(BigDecimal.valueOf(100))
                    .setScale(2, RoundingMode.HALF_UP);
        } else {
            status = "NOT_APPLICABLE";
            percentageChange = null;
        }

        return ComparativeMetricDto.builder()
                .currentValue(curr)
                .comparisonValue(comp)
                .absoluteDelta(absoluteDelta)
                .percentageChange(percentageChange)
                .status(status)
                .build();
    }

    @Transactional(readOnly = true)
    public ComparativeSalesOverviewDto generateComparativeSalesOverview(String tenantId, Instant start, Instant end, String mode) {
        return generateComparativeSalesOverview(tenantId, start, end, mode, null);
    }

    @Transactional(readOnly = true)
    public ComparativeSalesOverviewDto generateComparativeSalesOverview(String tenantId, Instant start, Instant end, String mode, Long locationId) {
        String comparisonMode = (mode != null && !mode.isBlank()) ? mode.trim().toUpperCase() : "PREVIOUS_PERIOD";
        if (!List.of("PREVIOUS_PERIOD", "PREVIOUS_MONTH", "SAME_PERIOD_LAST_YEAR").contains(comparisonMode)) {
            comparisonMode = "PREVIOUS_PERIOD";
        }

        Instant[] compDates = calculateComparisonDates(start, end, comparisonMode);
        Instant compStart = compDates[0];
        Instant compEnd = compDates[1];

        SalesOverviewDto currentOverview = generateSalesOverview(tenantId, start, end, locationId);
        List<SalesTrendItemDto> currentTrend = generateSalesTrend(tenantId, start, end, locationId);

        SalesOverviewDto compOverview = generateSalesOverview(tenantId, compStart, compEnd, locationId);
        List<SalesTrendItemDto> compTrend = generateSalesTrend(tenantId, compStart, compEnd, locationId);

        ComparativeMetricDto grossBilling = calculateComparativeMetric(
                currentOverview.getGrossBillingAmount(),
                compOverview.getGrossBillingAmount()
        );

        ComparativeMetricDto invoiceCount = calculateComparativeMetric(
                BigDecimal.valueOf(currentOverview.getTotalInvoices() != null ? currentOverview.getTotalInvoices() : 0L),
                BigDecimal.valueOf(compOverview.getTotalInvoices() != null ? compOverview.getTotalInvoices() : 0L)
        );

        ComparativeMetricDto aov = calculateComparativeMetric(
                currentOverview.getAverageInvoiceValue(),
                compOverview.getAverageInvoiceValue()
        );

        ComparativeMetricDto collections = calculateComparativeMetric(
                currentOverview.getActualCollections(),
                compOverview.getActualCollections()
        );

        ComparativeMetricDto netBilling = calculateComparativeMetric(
                currentOverview.getNetBillingValue(),
                compOverview.getNetBillingValue()
        );

        return ComparativeSalesOverviewDto.builder()
                .tenantId(tenantId)
                .comparisonMode(comparisonMode)
                .currentPeriodStart(currentOverview.getPeriodStart())
                .currentPeriodEnd(currentOverview.getPeriodEnd())
                .comparisonPeriodStart(compStart)
                .comparisonPeriodEnd(compEnd)
                .grossBilling(grossBilling)
                .invoiceCount(invoiceCount)
                .averageOrderValue(aov)
                .actualCollections(collections)
                .netBillingValue(netBilling)
                .currentTrend(currentTrend)
                .comparisonTrend(compTrend)
                .netBillingSemantics(currentOverview.getNetBillingSemantics())
                .build();
    }

    // =========================================================================
    // 1.2 STAFF & SALESPERSON PERFORMANCE ANALYTICS (PHASE 5.2)
    // =========================================================================

    @Transactional(readOnly = true)
    public StaffPerformanceReportDto generateStaffPerformanceReport(String tenantId, Instant start, Instant end, UserPrincipal principal) {
        // 1. Role & Permission check
        boolean isStaff = principal != null && principal.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_STAFF"));
        Long targetStaffId = null;
        String scope = "TENANT_WIDE";

        if (isStaff) {
            validateSalesAccess(tenantId, principal);
            targetStaffId = principal.getId();
            scope = "STAFF_SELF";
        }

        // 2. Validate / Default Date Range
        Instant s = start;
        Instant e = end;
        if (s == null || e == null) {
            Instant now = clock != null ? clock.instant() : Instant.now();
            ZonedDateTime nowIst = now.atZone(ASIA_KOLKATA);
            if (e == null) {
                e = nowIst.toLocalDate().plusDays(1).atStartOfDay(ASIA_KOLKATA).toInstant();
            }
            if (s == null) {
                s = nowIst.toLocalDate().atStartOfDay(ASIA_KOLKATA).toInstant();
            }
        }
        if (s.isAfter(e)) {
            throw new IllegalArgumentException("startDate must be before or equal to endDate");
        }

        // 3. Database Aggregations
        List<SalespersonSalesProjection> salesList = saleRepository.aggregateSalespersonSales(tenantId, targetStaffId, s, e);
        List<SalespersonUnitsProjection> unitsList = saleRepository.aggregateSalespersonUnits(tenantId, targetStaffId, s, e);
        List<SalespersonOriginReturnsProjection> originReturnsList = returnRepository.aggregateSalesOriginReturns(tenantId, targetStaffId, s, e);
        List<SalespersonOriginReturnUnitsProjection> originReturnUnitsList = returnRepository.aggregateSalesOriginReturnUnits(tenantId, targetStaffId, s, e);
        List<StaffReturnWorkloadProjection> workloadList = returnRepository.aggregateStaffReturnWorkload(tenantId, targetStaffId, s, e);

        // 4. Map-based lookups
        Map<Long, Long> unitsMap = new HashMap<>();
        for (SalespersonUnitsProjection u : unitsList) {
            unitsMap.put(u.getStaffId(), u.getUnitsSold());
        }

        Map<Long, SalespersonOriginReturnsProjection> originReturnsMap = new HashMap<>();
        for (SalespersonOriginReturnsProjection r : originReturnsList) {
            originReturnsMap.put(r.getStaffId(), r);
        }

        Map<Long, Long> originUnitsMap = new HashMap<>();
        for (SalespersonOriginReturnUnitsProjection ru : originReturnUnitsList) {
            originUnitsMap.put(ru.getStaffId(), ru.getReturnedUnits());
        }

        Map<Long, StaffReturnWorkloadProjection> workloadMap = new HashMap<>();
        for (StaffReturnWorkloadProjection w : workloadList) {
            workloadMap.put(w.getProcessedById(), w);
        }

        // 5. Merge into SalespersonPerformanceDto records
        Map<Long, SalespersonPerformanceDto> performanceMap = new LinkedHashMap<>();

        for (SalespersonSalesProjection sp : salesList) {
            Long staffId = sp.getStaffId();
            String staffName = sp.getStaffName() != null ? sp.getStaffName() : "System / Unassigned";
            String attributionType = staffId != null ? "ASSIGNED" : "UNASSIGNED";
            long invoiceCount = sp.getInvoiceCount() != null ? sp.getInvoiceCount() : 0L;
            BigDecimal gross = sp.getGrossBilling() != null ? sp.getGrossBilling() : BigDecimal.ZERO;
            long unitsSold = unitsMap.getOrDefault(staffId, 0L);
            BigDecimal aov = invoiceCount > 0 ? gross.divide(BigDecimal.valueOf(invoiceCount), 2, RoundingMode.HALF_UP) : BigDecimal.ZERO;

            SalespersonOriginReturnsProjection retProj = originReturnsMap.get(staffId);
            long retCount = retProj != null && retProj.getReturnCount() != null ? retProj.getReturnCount() : 0L;
            BigDecimal refundAmt = retProj != null && retProj.getNetRefundAmount() != null ? retProj.getNetRefundAmount() : BigDecimal.ZERO;
            long returnedUnits = originUnitsMap.getOrDefault(staffId, 0L);

            BigDecimal returnRate = null;
            String returnRateStatus;
            if (unitsSold > 0) {
                returnRate = BigDecimal.valueOf(returnedUnits)
                        .multiply(BigDecimal.valueOf(100))
                        .divide(BigDecimal.valueOf(unitsSold), 2, RoundingMode.HALF_UP);
                returnRateStatus = "AVAILABLE";
            } else if (returnedUnits > 0) {
                returnRateStatus = "UNSUPPORTED_DATA_GAP";
            } else {
                returnRateStatus = "NO_SALES";
            }

            StaffReturnWorkloadProjection wl = workloadMap.get(staffId);
            long procCount = wl != null && wl.getProcessedCount() != null ? wl.getProcessedCount() : 0L;
            BigDecimal procRefund = wl != null && wl.getNetRefundAmount() != null ? wl.getNetRefundAmount() : BigDecimal.ZERO;
            BigDecimal procExch = wl != null && wl.getAdditionalPaymentAmount() != null ? wl.getAdditionalPaymentAmount() : BigDecimal.ZERO;

            SalespersonPerformanceDto dto = SalespersonPerformanceDto.builder()
                    .staffId(staffId)
                    .staffName(staffName)
                    .attributionType(attributionType)
                    .completedInvoices(invoiceCount)
                    .grossBilling(gross)
                    .unitsSold(unitsSold)
                    .averageOrderValue(aov)
                    .originReturnCount(retCount)
                    .originReturnedUnits(returnedUnits)
                    .originRefundAmount(refundAmt)
                    .returnRateUnits(returnRate)
                    .returnRateStatus(returnRateStatus)
                    .processedReturnCount(procCount)
                    .processedRefundAmount(procRefund)
                    .processedExchangeAdditions(procExch)
                    .build();

            performanceMap.put(staffId, dto);
        }

        // Add any staff members who only processed returns (zero sales in period)
        for (StaffReturnWorkloadProjection wl : workloadList) {
            Long pId = wl.getProcessedById();
            if (pId != null && !performanceMap.containsKey(pId)) {
                SalespersonPerformanceDto dto = SalespersonPerformanceDto.builder()
                        .staffId(pId)
                        .staffName(wl.getProcessedByName() != null ? wl.getProcessedByName() : "Staff #" + pId)
                        .attributionType("ASSIGNED")
                        .completedInvoices(0L)
                        .grossBilling(BigDecimal.ZERO)
                        .unitsSold(0L)
                        .averageOrderValue(BigDecimal.ZERO)
                        .originReturnCount(0L)
                        .originReturnedUnits(0L)
                        .originRefundAmount(BigDecimal.ZERO)
                        .returnRateUnits(null)
                        .returnRateStatus("NO_SALES")
                        .processedReturnCount(wl.getProcessedCount() != null ? wl.getProcessedCount() : 0L)
                        .processedRefundAmount(wl.getNetRefundAmount() != null ? wl.getNetRefundAmount() : BigDecimal.ZERO)
                        .processedExchangeAdditions(wl.getAdditionalPaymentAmount() != null ? wl.getAdditionalPaymentAmount() : BigDecimal.ZERO)
                        .build();

                performanceMap.put(pId, dto);
            }
        }

        List<SalespersonPerformanceDto> resultList = new ArrayList<>(performanceMap.values());

        // 6. Aggregate Summary Totals & Top Performer
        BigDecimal totalSales = BigDecimal.ZERO;
        long totalInvoices = 0L;
        long totalUnits = 0L;
        int activeCount = 0;
        String topPerformerName = null;
        BigDecimal topPerformerBilling = BigDecimal.ZERO;

        for (SalespersonPerformanceDto p : resultList) {
            totalSales = totalSales.add(p.getGrossBilling());
            totalInvoices += p.getCompletedInvoices();
            totalUnits += p.getUnitsSold();
            if (p.getCompletedInvoices() > 0) {
                activeCount++;
            }
            if (p.getGrossBilling().compareTo(topPerformerBilling) > 0 && p.getStaffId() != null) {
                topPerformerBilling = p.getGrossBilling();
                topPerformerName = p.getStaffName();
            }
        }

        // For STAFF_SELF scope, suppress shop-wide leaderboard / top performer details
        if (isStaff) {
            topPerformerName = null;
            topPerformerBilling = null;
        }

        return StaffPerformanceReportDto.builder()
                .tenantId(tenantId)
                .periodStart(s)
                .periodEnd(e)
                .scope(scope)
                .totalAttributedSales(totalSales)
                .totalCompletedInvoices(totalInvoices)
                .totalUnitsSold(totalUnits)
                .activeSalespersonCount(activeCount)
                .topPerformerName(topPerformerName)
                .topPerformerBilling(topPerformerBilling)
                .salespersons(resultList)
                .build();
    }

    @Transactional(readOnly = true)
    public List<HourlyRushItemDto> generateHourlyRush(String tenantId, Instant start, Instant end) {
        return generateHourlyRush(tenantId, start, end, null);
    }

    @Transactional(readOnly = true)
    public List<HourlyRushItemDto> generateHourlyRush(String tenantId, Instant start, Instant end, Long locationId) {
        List<HourlyRushProjection> projections = locationId != null
                ? saleRepository.aggregateHourlyRushByLocation(tenantId, locationId, start, end)
                : saleRepository.aggregateHourlyRush(tenantId, start, end);
        Map<Integer, HourlyRushProjection> map = new HashMap<>();
        for (HourlyRushProjection p : projections) {
            map.put(p.getHourOfDay(), p);
        }

        List<HourlyRushItemDto> result = new ArrayList<>();
        // Standard store hours 09:00 to 22:00
        for (int hour = 9; hour <= 22; hour++) {
            HourlyRushProjection p = map.get(hour);
            String label = String.format("%02d:00 - %02d:00", hour, hour + 1);
            result.add(HourlyRushItemDto.builder()
                    .hourOfDay(hour)
                    .timeSlotLabel(label)
                    .invoiceCount(p != null ? p.getInvoiceCount() : 0L)
                    .billingAmount(p != null ? p.getBillingAmount() : BigDecimal.ZERO)
                    .unitsSold(0L)
                    .build());
        }
        return result;
    }

    @Transactional(readOnly = true)
    public Page<ProductSalesDto> generateProductSales(String tenantId, Instant start, Instant end, Pageable pageable) {
        return generateProductSales(tenantId, start, end, pageable, null);
    }

    @Transactional(readOnly = true)
    public Page<ProductSalesDto> generateProductSales(String tenantId, Instant start, Instant end, Pageable pageable, Long locationId) {
        Page<ProductSalesProjection> page = locationId != null
                ? saleItemRepository.aggregateProductSalesByLocation(tenantId, locationId, start, end, pageable)
                : saleItemRepository.aggregateProductSales(tenantId, start, end, pageable);
        return page.map(p -> ProductSalesDto.builder()
                .productId(p.getProductId())
                .articleNumber(p.getArticleNumber())
                .productName(p.getProductName())
                .brandName(p.getBrandName())
                .categoryName(p.getCategoryName())
                .unitsSold(p.getUnitsSold())
                .grossSalesAmount(p.getGrossSalesAmount())
                .invoiceCount(p.getInvoiceCount())
                .build());
    }

    @Transactional(readOnly = true)
    public BrandCategoryContributionDto generateBrandCategoryContribution(String tenantId, Instant start, Instant end) {
        return generateBrandCategoryContribution(tenantId, start, end, null);
    }

    @Transactional(readOnly = true)
    public BrandCategoryContributionDto generateBrandCategoryContribution(String tenantId, Instant start, Instant end, Long locationId) {
        List<BrandContributionProjection> brandProjs = locationId != null
                ? saleItemRepository.aggregateBrandContributionByLocation(tenantId, locationId, start, end)
                : saleItemRepository.aggregateBrandContribution(tenantId, start, end);
        List<CategoryContributionProjection> catProjs = locationId != null
                ? saleItemRepository.aggregateCategoryContributionByLocation(tenantId, locationId, start, end)
                : saleItemRepository.aggregateCategoryContribution(tenantId, start, end);
        List<ArticleContributionProjection> articleProjs = locationId != null
                ? saleItemRepository.aggregateArticleContributionByLocation(tenantId, locationId, start, end)
                : saleItemRepository.aggregateArticleContribution(tenantId, start, end);

        List<BrandReturnProjection> brandReturns = returnItemRepository.aggregateBrandReturns(tenantId, start, end);
        List<CategoryReturnProjection> catReturns = returnItemRepository.aggregateCategoryReturns(tenantId, start, end);
        List<ArticleReturnProjection> articleReturns = returnItemRepository.aggregateArticleReturns(tenantId, start, end);

        List<BrandExchangeProjection> brandExchanges = exchangeItemRepository.aggregateBrandExchanges(tenantId, start, end);
        List<CategoryExchangeProjection> catExchanges = exchangeItemRepository.aggregateCategoryExchanges(tenantId, start, end);

        Map<String, BrandReturnProjection> brandReturnMap = brandReturns.stream()
                .collect(Collectors.toMap(
                        r -> r.getBrandId() != null ? String.valueOf(r.getBrandId()) : "UNBRANDED_" + r.getBrandName(),
                        r -> r,
                        (r1, r2) -> r1
                ));

        Map<String, CategoryReturnProjection> catReturnMap = catReturns.stream()
                .collect(Collectors.toMap(
                        r -> r.getCategoryId() != null ? String.valueOf(r.getCategoryId()) : "GENERAL_" + r.getCategoryName(),
                        r -> r,
                        (r1, r2) -> r1
                ));

        Map<String, BrandExchangeProjection> brandExchangeMap = brandExchanges.stream()
                .collect(Collectors.toMap(
                        e -> e.getBrandId() != null ? String.valueOf(e.getBrandId()) : "UNBRANDED_" + e.getBrandName(),
                        e -> e,
                        (e1, e2) -> e1
                ));

        Map<String, CategoryExchangeProjection> catExchangeMap = catExchanges.stream()
                .collect(Collectors.toMap(
                        e -> e.getCategoryId() != null ? String.valueOf(e.getCategoryId()) : "GENERAL_" + e.getCategoryName(),
                        e -> e,
                        (e1, e2) -> e1
                ));

        Map<Long, ArticleReturnProjection> articleReturnMap = articleReturns.stream()
                .collect(Collectors.toMap(
                        ArticleReturnProjection::getProductId,
                        r -> r,
                        (r1, r2) -> r1
                ));

        BigDecimal totalGrossSales = BigDecimal.ZERO;
        BigDecimal totalDiscountAmount = BigDecimal.ZERO;
        BigDecimal totalNetSales = BigDecimal.ZERO;
        long totalUnitsSold = 0L;

        for (BrandContributionProjection bp : brandProjs) {
            if (bp.getGrossSalesAmount() != null) totalGrossSales = totalGrossSales.add(bp.getGrossSalesAmount());
            if (bp.getDiscountAmount() != null) totalDiscountAmount = totalDiscountAmount.add(bp.getDiscountAmount());
            if (bp.getNetItemSalesAmount() != null) totalNetSales = totalNetSales.add(bp.getNetItemSalesAmount());
            if (bp.getUnitsSold() != null) totalUnitsSold += bp.getUnitsSold();
        }

        SalesOverviewProjection salesOverview = saleRepository.aggregateSalesOverview(tenantId, start, end);
        long totalInvoices = salesOverview != null && salesOverview.getTotalInvoices() != null ? salesOverview.getTotalInvoices() : 0L;

        boolean hasRevenueDenominator = totalNetSales.compareTo(BigDecimal.ZERO) > 0;
        boolean hasUnitDenominator = totalUnitsSold > 0;

        List<TopSellingArticleDto> allArticles = new ArrayList<>();
        for (ArticleContributionProjection ap : articleProjs) {
            ArticleReturnProjection ret = ap.getProductId() != null ? articleReturnMap.get(ap.getProductId()) : null;
            allArticles.add(TopSellingArticleDto.builder()
                    .productId(ap.getProductId())
                    .articleNumber(ap.getArticleNumber())
                    .productName(ap.getProductName())
                    .brandId(ap.getBrandId())
                    .brandName(ap.getBrandName() != null ? ap.getBrandName() : "Unbranded")
                    .categoryId(ap.getCategoryId())
                    .categoryName(ap.getCategoryName() != null ? ap.getCategoryName() : "General")
                    .unitsSold(ap.getUnitsSold() != null ? ap.getUnitsSold() : 0L)
                    .grossSalesAmount(ap.getGrossSalesAmount() != null ? ap.getGrossSalesAmount() : BigDecimal.ZERO)
                    .discountAmount(ap.getDiscountAmount() != null ? ap.getDiscountAmount() : BigDecimal.ZERO)
                    .netItemSalesAmount(ap.getNetItemSalesAmount() != null ? ap.getNetItemSalesAmount() : BigDecimal.ZERO)
                    .invoiceCount(ap.getInvoiceCount() != null ? ap.getInvoiceCount() : 0L)
                    .returnedUnits(ret != null && ret.getUnitsReturned() != null ? ret.getUnitsReturned() : 0L)
                    .build());
        }

        Map<String, List<TopSellingArticleDto>> articlesByBrand = allArticles.stream()
                .collect(Collectors.groupingBy(
                        a -> a.getBrandId() != null ? String.valueOf(a.getBrandId()) : "UNBRANDED_" + a.getBrandName()
                ));

        Map<String, BrandContributionProjection> brandProjMap = new LinkedHashMap<>();
        for (BrandContributionProjection bp : brandProjs) {
            String key = bp.getBrandId() != null ? String.valueOf(bp.getBrandId()) : "UNBRANDED_" + bp.getBrandName();
            brandProjMap.put(key, bp);
        }

        Set<String> allBrandKeys = new LinkedHashSet<>(brandProjMap.keySet());
        allBrandKeys.addAll(brandReturnMap.keySet());
        allBrandKeys.addAll(brandExchangeMap.keySet());

        List<BrandContributionDto> brandDtos = new ArrayList<>();
        for (String key : allBrandKeys) {
            BrandContributionProjection bp = brandProjMap.get(key);
            BrandReturnProjection ret = brandReturnMap.get(key);
            BrandExchangeProjection exc = brandExchangeMap.get(key);

            Long brandId = bp != null ? bp.getBrandId() : (exc != null ? exc.getBrandId() : (ret != null ? ret.getBrandId() : null));
            String brandName = bp != null ? bp.getBrandName() : (exc != null ? exc.getBrandName() : (ret != null ? ret.getBrandName() : "Unbranded"));

            BigDecimal gross = bp != null && bp.getGrossSalesAmount() != null ? bp.getGrossSalesAmount() : BigDecimal.ZERO;
            BigDecimal discount = bp != null && bp.getDiscountAmount() != null ? bp.getDiscountAmount() : BigDecimal.ZERO;
            BigDecimal netSales = bp != null && bp.getNetItemSalesAmount() != null ? bp.getNetItemSalesAmount() : BigDecimal.ZERO;
            long units = bp != null && bp.getUnitsSold() != null ? bp.getUnitsSold() : 0L;
            long invoices = bp != null && bp.getInvoiceCount() != null ? bp.getInvoiceCount() : 0L;

            BigDecimal revShare = hasRevenueDenominator
                    ? netSales.multiply(BigDecimal.valueOf(100)).divide(totalNetSales, 2, RoundingMode.HALF_UP)
                    : null;

            BigDecimal unitShare = hasUnitDenominator
                    ? BigDecimal.valueOf(units).multiply(BigDecimal.valueOf(100)).divide(BigDecimal.valueOf(totalUnitsSold), 2, RoundingMode.HALF_UP)
                    : null;

            brandDtos.add(BrandContributionDto.builder()
                    .brandId(brandId)
                    .brandName(brandName != null ? brandName : "Unbranded")
                    .grossSalesAmount(gross)
                    .discountAmount(discount)
                    .netItemSalesAmount(netSales)
                    .unitsSold(units)
                    .invoiceCount(invoices)
                    .revenueSharePercentage(revShare)
                    .unitSharePercentage(unitShare)
                    .returnedUnits(ret != null && ret.getUnitsReturned() != null ? ret.getUnitsReturned() : 0L)
                    .returnedRefundAmount(ret != null && ret.getRefundAmount() != null ? ret.getRefundAmount() : BigDecimal.ZERO)
                    .replacementUnits(exc != null && exc.getReplacementUnits() != null ? exc.getReplacementUnits() : 0L)
                    .replacementValue(exc != null && exc.getReplacementValue() != null ? exc.getReplacementValue() : BigDecimal.ZERO)
                    .topArticles(articlesByBrand.getOrDefault(key, List.of()))
                    .build());
        }

        Map<String, CategoryContributionProjection> catProjMap = new LinkedHashMap<>();
        for (CategoryContributionProjection cp : catProjs) {
            String key = cp.getCategoryId() != null ? String.valueOf(cp.getCategoryId()) : "GENERAL_" + cp.getCategoryName();
            catProjMap.put(key, cp);
        }

        Set<String> allCatKeys = new LinkedHashSet<>(catProjMap.keySet());
        allCatKeys.addAll(catReturnMap.keySet());
        allCatKeys.addAll(catExchangeMap.keySet());

        List<CategoryContributionDto> categoryDtos = new ArrayList<>();
        for (String key : allCatKeys) {
            CategoryContributionProjection cp = catProjMap.get(key);
            CategoryReturnProjection ret = catReturnMap.get(key);
            CategoryExchangeProjection exc = catExchangeMap.get(key);

            Long categoryId = cp != null ? cp.getCategoryId() : (exc != null ? exc.getCategoryId() : (ret != null ? ret.getCategoryId() : null));
            String categoryName = cp != null ? cp.getCategoryName() : (exc != null ? exc.getCategoryName() : (ret != null ? ret.getCategoryName() : "General"));

            BigDecimal gross = cp != null && cp.getGrossSalesAmount() != null ? cp.getGrossSalesAmount() : BigDecimal.ZERO;
            BigDecimal discount = cp != null && cp.getDiscountAmount() != null ? cp.getDiscountAmount() : BigDecimal.ZERO;
            BigDecimal netSales = cp != null && cp.getNetItemSalesAmount() != null ? cp.getNetItemSalesAmount() : BigDecimal.ZERO;
            long units = cp != null && cp.getUnitsSold() != null ? cp.getUnitsSold() : 0L;
            long invoices = cp != null && cp.getInvoiceCount() != null ? cp.getInvoiceCount() : 0L;

            BigDecimal revShare = hasRevenueDenominator
                    ? netSales.multiply(BigDecimal.valueOf(100)).divide(totalNetSales, 2, RoundingMode.HALF_UP)
                    : null;

            BigDecimal unitShare = hasUnitDenominator
                    ? BigDecimal.valueOf(units).multiply(BigDecimal.valueOf(100)).divide(BigDecimal.valueOf(totalUnitsSold), 2, RoundingMode.HALF_UP)
                    : null;

            categoryDtos.add(CategoryContributionDto.builder()
                    .categoryId(categoryId)
                    .categoryName(categoryName != null ? categoryName : "General")
                    .grossSalesAmount(gross)
                    .discountAmount(discount)
                    .netItemSalesAmount(netSales)
                    .unitsSold(units)
                    .invoiceCount(invoices)
                    .revenueSharePercentage(revShare)
                    .unitSharePercentage(unitShare)
                    .returnedUnits(ret != null && ret.getUnitsReturned() != null ? ret.getUnitsReturned() : 0L)
                    .returnedRefundAmount(ret != null && ret.getRefundAmount() != null ? ret.getRefundAmount() : BigDecimal.ZERO)
                    .replacementUnits(exc != null && exc.getReplacementUnits() != null ? exc.getReplacementUnits() : 0L)
                    .replacementValue(exc != null && exc.getReplacementValue() != null ? exc.getReplacementValue() : BigDecimal.ZERO)
                    .build());
        }

        return BrandCategoryContributionDto.builder()
                .startDate(start)
                .endDate(end)
                .totalGrossSales(totalGrossSales)
                .totalDiscountAmount(totalDiscountAmount)
                .totalNetSales(totalNetSales)
                .totalUnitsSold(totalUnitsSold)
                .totalInvoices(totalInvoices)
                .brands(brandDtos)
                .categories(categoryDtos)
                .topArticles(allArticles)
                .metricSemantics("POS_DIRECT_SALES_WITH_SEPARATE_RETURNS_AND_EXCHANGES")
                .revenueShareStatus(hasRevenueDenominator ? "AVAILABLE" : "ZERO_DENOMINATOR")
                .unitShareStatus(hasUnitDenominator ? "AVAILABLE" : "ZERO_DENOMINATOR")
                .build();
    }

    @Transactional(readOnly = true)
    public List<ProductVelocityDto> generateProductVelocity(String tenantId, Instant start, Instant end) {
        List<VariantSoldProjection> soldList = saleItemRepository.aggregateSoldUnitsByVariant(tenantId, start, end);
        Map<Long, Long> soldMap = soldList.stream().collect(Collectors.toMap(VariantSoldProjection::getVariantId, VariantSoldProjection::getGrossUnitsSold));

        List<VariantReturnedProjection> returnList = returnItemRepository.aggregateReturnedUnitsByVariant(tenantId, start, end);
        Map<Long, Long> returnMap = returnList.stream().collect(Collectors.toMap(VariantReturnedProjection::getVariantId, VariantReturnedProjection::getUnitsReturned));

        List<VariantExchangedProjection> exchangeList = exchangeItemRepository.aggregateExchangedUnitsByVariant(tenantId, start, end);
        Map<Long, Long> exchangeMap = exchangeList.stream().collect(Collectors.toMap(VariantExchangedProjection::getVariantId, VariantExchangedProjection::getUnitsExchangedIn));

        List<InventoryRepository.VelocityInventoryProjection> projections = inventoryRepository.findVelocityInventoryProjections(tenantId);
        List<ProductVelocityDto> dtos = new ArrayList<>();

        if (projections != null && !projections.isEmpty()) {
            for (InventoryRepository.VelocityInventoryProjection proj : projections) {
                Long vId = proj.getVariantId();
                long gross = soldMap.getOrDefault(vId, 0L);
                long ret = returnMap.getOrDefault(vId, 0L);
                long exc = exchangeMap.getOrDefault(vId, 0L);
                long net = gross - ret + exc;
                dtos.add(buildProductVelocityDto(
                        vId, proj.getProductId(), proj.getSku(), proj.getProductName(),
                        proj.getArticleNumber(), proj.getBrandName(), proj.getSizeValue(),
                        proj.getColor(), gross, ret, exc, net,
                        proj.getQuantity() != null ? proj.getQuantity() : 0
                ));
            }
        } else {
            List<Inventory> inventoryList = inventoryRepository.findByTenantId(tenantId);
            for (Inventory inv : inventoryList) {
                ProductVariant v = inv.getVariant();
                if (v == null) continue;
                Long vId = v.getId();
                long gross = soldMap.getOrDefault(vId, 0L);
                long ret = returnMap.getOrDefault(vId, 0L);
                long exc = exchangeMap.getOrDefault(vId, 0L);
                long net = gross - ret + exc;
                dtos.add(buildProductVelocityDto(
                        vId,
                        v.getProduct() != null ? v.getProduct().getId() : null,
                        v.getSku(),
                        v.getProduct() != null ? v.getProduct().getName() : "-",
                        v.getProduct() != null && v.getProduct().getArticleNumber() != null ? v.getProduct().getArticleNumber() : "-",
                        v.getProduct() != null && v.getProduct().getBrand() != null ? v.getProduct().getBrand().getName() : "-",
                        v.getSizeValue(),
                        v.getColor(),
                        gross, ret, exc, net,
                        inv.getQuantity()
                ));
            }
        }

        dtos.sort(Comparator.comparing(ProductVelocityDto::getNetUnitsMoved).reversed());
        return dtos;
    }

    private ProductVelocityDto buildProductVelocityDto(
            Long variantId, Long productId, String sku, String productName,
            String articleNumber, String brandName, String sizeValue, String color,
            long gross, long ret, long exc, long net, int currentStockQuantity
    ) {
        String classification;
        if (net >= 20) {
            classification = "FAST_MOVING";
        } else if (net >= 5) {
            classification = "MODERATE";
        } else if (net > 0) {
            classification = "SLOW_MOVING";
        } else {
            classification = "DEAD_STOCK";
        }

        return ProductVelocityDto.builder()
                .variantId(variantId)
                .productId(productId)
                .sku(sku)
                .productName(productName != null ? productName : "-")
                .articleNumber(articleNumber != null ? articleNumber : "-")
                .brandName(brandName != null ? brandName : "-")
                .sizeValue(sizeValue)
                .color(color)
                .grossUnitsSold(gross)
                .unitsReturned(ret)
                .unitsExchangedIn(exc)
                .netUnitsMoved(net)
                .currentStockQuantity(currentStockQuantity)
                .velocityClassification(classification)
                .build();
    }

    // =========================================================================
    // 2. REGISTER EOD & COLLECTIONS
    // =========================================================================

    @Transactional(readOnly = true)
    public RegisterEodDto generateRegisterEod(String tenantId, Instant start, Instant end, UserPrincipal principal) {
        return generateRegisterEod(tenantId, start, end, null, principal);
    }

    @Transactional(readOnly = true)
    public RegisterEodDto generateRegisterEod(String tenantId, Instant start, Instant end, Long locationId, UserPrincipal principal) {
        boolean isStaff = principal != null && principal.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_STAFF"));
        StaffReportPermission perm = isStaff ? permissionRepository.findByTenantIdAndUserId(tenantId, principal.getId()).orElse(null) : null;
        boolean canViewCollections = !isStaff || (perm != null && Boolean.TRUE.equals(perm.getCanViewCollections()));

        List<PaymentMethodSummaryProjection> posPayments;
        if (locationId != null) {
            posPayments = isStaff && !canViewCollections
                    ? salePaymentRepository.aggregateSalePaymentsByMethodAndSalespersonAndLocation(tenantId, locationId, principal.getId(), start, end)
                    : salePaymentRepository.aggregateSalePaymentsByMethodAndLocation(tenantId, locationId, start, end);
        } else {
            posPayments = isStaff && !canViewCollections
                    ? salePaymentRepository.aggregateSalePaymentsByMethodAndSalesperson(tenantId, principal.getId(), start, end)
                    : salePaymentRepository.aggregateSalePaymentsByMethod(tenantId, start, end);
        }

        // Customer Udhari settlements are tenant-wide; exclude when filtering by a specific branch drawer
        List<PaymentMethodSummaryProjection> udhariPayments = locationId != null
                ? List.of()
                : (isStaff && !canViewCollections
                        ? customerPaymentRepository.aggregateCustomerPaymentsByMethodAndStaff(tenantId, principal.getUsername(), start, end)
                        : customerPaymentRepository.aggregateCustomerPaymentsByMethod(tenantId, start, end));

        ReturnSummaryProjection returnProj;
        BigDecimal cashRefunds;
        BigDecimal upiRefunds;
        BigDecimal cashExchangeAdd;
        BigDecimal upiExchangeAdd;
        if (locationId != null) {
            returnProj = isStaff && !canViewCollections
                    ? returnRepository.aggregateReturnSummaryByProcessedByAndLocation(tenantId, locationId, principal.getId(), start, end)
                    : returnRepository.aggregateReturnSummaryByLocation(tenantId, locationId, start, end);
            cashRefunds = isStaff && !canViewCollections
                    ? returnRepository.sumRefundsByMethodAndProcessedByAndLocation(tenantId, locationId, "CASH", principal.getId(), start, end)
                    : returnRepository.sumRefundsByMethodAndLocation(tenantId, locationId, "CASH", start, end);
            upiRefunds = isStaff && !canViewCollections
                    ? returnRepository.sumRefundsByMethodAndProcessedByAndLocation(tenantId, locationId, "UPI", principal.getId(), start, end)
                    : returnRepository.sumRefundsByMethodAndLocation(tenantId, locationId, "UPI", start, end);
            cashExchangeAdd = isStaff && !canViewCollections
                    ? returnRepository.sumExchangeAdditionsByMethodAndProcessedByAndLocation(tenantId, locationId, "CASH", principal.getId(), start, end)
                    : returnRepository.sumExchangeAdditionsByMethodAndLocation(tenantId, locationId, "CASH", start, end);
            upiExchangeAdd = isStaff && !canViewCollections
                    ? returnRepository.sumExchangeAdditionsByMethodAndProcessedByAndLocation(tenantId, locationId, "UPI", principal.getId(), start, end)
                    : returnRepository.sumExchangeAdditionsByMethodAndLocation(tenantId, locationId, "UPI", start, end);
        } else {
            returnProj = isStaff && !canViewCollections
                    ? returnRepository.aggregateReturnSummaryByProcessedBy(tenantId, principal.getId(), start, end)
                    : returnRepository.aggregateReturnSummary(tenantId, start, end);
            cashRefunds = isStaff && !canViewCollections
                    ? returnRepository.sumRefundsByMethodAndProcessedBy(tenantId, "CASH", principal.getId(), start, end)
                    : returnRepository.sumRefundsByMethod(tenantId, "CASH", start, end);
            upiRefunds = isStaff && !canViewCollections
                    ? returnRepository.sumRefundsByMethodAndProcessedBy(tenantId, "UPI", principal.getId(), start, end)
                    : returnRepository.sumRefundsByMethod(tenantId, "UPI", start, end);
            cashExchangeAdd = isStaff && !canViewCollections
                    ? returnRepository.sumExchangeAdditionsByMethodAndProcessedBy(tenantId, "CASH", principal.getId(), start, end)
                    : returnRepository.sumExchangeAdditionsByMethod(tenantId, "CASH", start, end);
            upiExchangeAdd = isStaff && !canViewCollections
                    ? returnRepository.sumExchangeAdditionsByMethodAndProcessedBy(tenantId, "UPI", principal.getId(), start, end)
                    : returnRepository.sumExchangeAdditionsByMethod(tenantId, "UPI", start, end);
        }
        BigDecimal recordedReturnAmount = returnProj != null && returnProj.getTotalReturnAmount() != null
                ? returnProj.getTotalReturnAmount()
                : BigDecimal.ZERO;

        Map<String, RegisterEodDto.TenderCollectionSummary> tenderMap = new LinkedHashMap<>();
        tenderMap.put("CASH", RegisterEodDto.TenderCollectionSummary.builder()
                .paymentMethod("CASH")
                .posSaleAmount(BigDecimal.ZERO)
                .udhariSettlementAmount(BigDecimal.ZERO)
                .exchangeAdditionAmount(cashExchangeAdd)
                .refundDisbursedAmount(cashRefunds)
                .netAmount(BigDecimal.ZERO)
                .transactionCount(0L)
                .build());

        tenderMap.put("UPI", RegisterEodDto.TenderCollectionSummary.builder()
                .paymentMethod("UPI")
                .posSaleAmount(BigDecimal.ZERO)
                .udhariSettlementAmount(BigDecimal.ZERO)
                .exchangeAdditionAmount(upiExchangeAdd)
                .refundDisbursedAmount(upiRefunds)
                .netAmount(BigDecimal.ZERO)
                .transactionCount(0L)
                .build());

        for (PaymentMethodSummaryProjection p : posPayments) {
            String m = p.getPaymentMethod().toUpperCase().trim();
            RegisterEodDto.TenderCollectionSummary t = tenderMap.computeIfAbsent(m, k -> RegisterEodDto.TenderCollectionSummary.builder()
                    .paymentMethod(k)
                    .posSaleAmount(BigDecimal.ZERO)
                    .udhariSettlementAmount(BigDecimal.ZERO)
                    .exchangeAdditionAmount(BigDecimal.ZERO)
                    .refundDisbursedAmount(BigDecimal.ZERO)
                    .netAmount(BigDecimal.ZERO)
                    .transactionCount(0L)
                    .build());
            t.setPosSaleAmount(p.getTotalAmount());
            t.setTransactionCount(t.getTransactionCount() + p.getPaymentCount());
        }

        for (PaymentMethodSummaryProjection up : udhariPayments) {
            String m = up.getPaymentMethod().toUpperCase().trim();
            RegisterEodDto.TenderCollectionSummary t = tenderMap.computeIfAbsent(m, k -> RegisterEodDto.TenderCollectionSummary.builder()
                    .paymentMethod(k)
                    .posSaleAmount(BigDecimal.ZERO)
                    .udhariSettlementAmount(BigDecimal.ZERO)
                    .exchangeAdditionAmount(BigDecimal.ZERO)
                    .refundDisbursedAmount(BigDecimal.ZERO)
                    .netAmount(BigDecimal.ZERO)
                    .transactionCount(0L)
                    .build());
            t.setUdhariSettlementAmount(up.getTotalAmount());
            t.setTransactionCount(t.getTransactionCount() + up.getPaymentCount());
        }

        BigDecimal totalPos = BigDecimal.ZERO;
        BigDecimal totalUdhari = BigDecimal.ZERO;
        BigDecimal totalExchangeAdd = cashExchangeAdd.add(upiExchangeAdd);
        BigDecimal totalRefunds = cashRefunds.add(upiRefunds);
        BigDecimal netCollections = BigDecimal.ZERO;

        for (RegisterEodDto.TenderCollectionSummary t : tenderMap.values()) {
            BigDecimal net = t.getPosSaleAmount()
                    .add(t.getUdhariSettlementAmount())
                    .add(t.getExchangeAdditionAmount())
                    .subtract(t.getRefundDisbursedAmount());
            t.setNetAmount(net);
            t.setNetRecordedMovement(net);
            totalPos = totalPos.add(t.getPosSaleAmount());
            totalUdhari = totalUdhari.add(t.getUdhariSettlementAmount());
            netCollections = netCollections.add(net);
        }

        RegisterEodDto.TenderCollectionSummary cashSum = tenderMap.get("CASH");
        RegisterEodDto.TenderCollectionSummary upiSum = tenderMap.get("UPI");
        BigDecimal netRecordedCash = cashSum != null ? cashSum.getNetRecordedMovement() : BigDecimal.ZERO;

        return RegisterEodDto.builder()
                .tenantId(tenantId)
                .periodStart(start)
                .periodEnd(end)
                .cashierStaffName(isStaff && !canViewCollections ? principal.getUsername() : null)
                .tenders(new ArrayList<>(tenderMap.values()))
                .totalPosCollections(totalPos)
                .totalUdhariSettlements(totalUdhari)
                .totalExchangeAdditionalCollected(totalExchangeAdd)
                .totalGrossInflow(totalPos.add(totalUdhari).add(totalExchangeAdd))
                .totalCashRefundsDisbursed(cashRefunds)
                .totalUpiRefundsDisbursed(upiRefunds)
                .totalRefundsDisbursed(totalRefunds)
                .totalRecordedReturnAmount(recordedReturnAmount)
                .netRecordedCashMovement(netRecordedCash)
                .netCashInDrawer(netRecordedCash)
                .netUpiSettlement(upiSum != null ? upiSum.getNetRecordedMovement() : BigDecimal.ZERO)
                .netTotalCollections(netCollections)
                .build();
    }

    // =========================================================================
    // 3. CUSTOMER UDHARI ANALYTICS
    // =========================================================================

    @Transactional(readOnly = true)
    public CustomerUdhariSummaryDto generateCustomerUdhariSummary(String tenantId) {
        long debtorCount = customerRepository.countCustomersWithOutstandingBalance(tenantId);
        BigDecimal totalOutstanding = customerRepository.getTotalOutstandingBalance(tenantId);
        BigDecimal totalCreditLimit = customerRepository.getTotalCreditLimitForDebtors(tenantId);

        BigDecimal utilization = (totalCreditLimit != null && totalCreditLimit.compareTo(BigDecimal.ZERO) > 0)
                ? totalOutstanding.divide(totalCreditLimit, 4, RoundingMode.HALF_UP).multiply(new BigDecimal("100")).setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        List<Customer> debtors = customerRepository.findByTenantIdAndCurrentBalanceGreaterThanOrderByCurrentBalanceDesc(tenantId, BigDecimal.ZERO);
        List<Customer> advanceCustomers = customerRepository.findByTenantIdAndCurrentBalanceLessThanOrderByCurrentBalanceAsc(tenantId, BigDecimal.ZERO);
        Instant now = clock.instant();

        // Batch-load ledger entries for all debtors and advance customers in a single query (eliminates N+1)
        List<Long> allCustomerIds = new ArrayList<>();
        if (debtors != null) debtors.forEach(c -> allCustomerIds.add(c.getId()));
        if (advanceCustomers != null) advanceCustomers.forEach(c -> allCustomerIds.add(c.getId()));
        Map<Long, List<CustomerLedgerEntry>> preloadedEntriesByCustomer = new HashMap<>();
        boolean batchLoaded = false;
        if (!allCustomerIds.isEmpty()) {
            List<CustomerLedgerEntry> batchEntries = customerLedgerEntryRepository
                    .findByTenantIdAndCustomerIdInOrderByCustomerIdAscCreatedAtAscIdAsc(tenantId, allCustomerIds);
            if (batchEntries != null && !batchEntries.isEmpty()) {
                batchLoaded = true;
                for (CustomerLedgerEntry e : batchEntries) {
                    if (e.getCustomer() != null) {
                        preloadedEntriesByCustomer
                                .computeIfAbsent(e.getCustomer().getId(), k -> new ArrayList<>())
                                .add(e);
                    }
                }
            }
        }

        BigDecimal port0To30 = BigDecimal.ZERO;
        BigDecimal port31To60 = BigDecimal.ZERO;
        BigDecimal port61To90 = BigDecimal.ZERO;
        BigDecimal portOver90 = BigDecimal.ZERO;
        BigDecimal portUnallocated = BigDecimal.ZERO;
        BigDecimal portAdvance = BigDecimal.ZERO;
        BigDecimal portDiscrepancy = BigDecimal.ZERO;
        List<CustomerAgingDto> debtorDtos = new ArrayList<>();

        if (debtors != null) {
            for (Customer c : debtors) {
                List<CustomerLedgerEntry> preloaded = batchLoaded
                        ? preloadedEntriesByCustomer.getOrDefault(c.getId(), List.of())
                        : null;
                CustomerAgingDto agingDto = calculateCustomerAging(c, now, preloaded);
                debtorDtos.add(agingDto);
                port0To30 = port0To30.add(agingDto.getCurrent0To30());
                port31To60 = port31To60.add(agingDto.getDays31To60());
                port61To90 = port61To90.add(agingDto.getDays61To90());
                portOver90 = portOver90.add(agingDto.getDaysOver90());
                portUnallocated = portUnallocated.add(agingDto.getUnallocatedBalance() != null ? agingDto.getUnallocatedBalance() : BigDecimal.ZERO);
                portAdvance = portAdvance.add(agingDto.getUnappliedAdvance() != null ? agingDto.getUnappliedAdvance() : BigDecimal.ZERO);
                portDiscrepancy = portDiscrepancy.add(agingDto.getReconciliationDiscrepancy() != null ? agingDto.getReconciliationDiscrepancy() : BigDecimal.ZERO);
            }
        }

        if (advanceCustomers != null) {
            for (Customer c : advanceCustomers) {
                List<CustomerLedgerEntry> preloaded = batchLoaded
                        ? preloadedEntriesByCustomer.getOrDefault(c.getId(), List.of())
                        : null;
                CustomerAgingDto agingDto = calculateCustomerAging(c, now, preloaded);
                debtorDtos.add(agingDto);
                port0To30 = port0To30.add(agingDto.getCurrent0To30());
                port31To60 = port31To60.add(agingDto.getDays31To60());
                port61To90 = port61To90.add(agingDto.getDays61To90());
                portOver90 = portOver90.add(agingDto.getDaysOver90());
                portUnallocated = portUnallocated.add(agingDto.getUnallocatedBalance() != null ? agingDto.getUnallocatedBalance() : BigDecimal.ZERO);
                portAdvance = portAdvance.add(agingDto.getUnappliedAdvance() != null ? agingDto.getUnappliedAdvance() : BigDecimal.ZERO);
                portDiscrepancy = portDiscrepancy.add(agingDto.getReconciliationDiscrepancy() != null ? agingDto.getReconciliationDiscrepancy() : BigDecimal.ZERO);
            }
        }

        BigDecimal netPortfolioBalance = (port0To30.add(port31To60).add(port61To90).add(portOver90))
                .subtract(portAdvance)
                .add(portUnallocated)
                .add(portDiscrepancy);

        return CustomerUdhariSummaryDto.builder()
                .tenantId(tenantId)
                .totalCustomersWithDebt(debtorCount)
                .totalOutstandingBalance(totalOutstanding)
                .totalCreditLimitAssigned(totalCreditLimit)
                .creditUtilizationPercentage(utilization)
                .agingCurrent0To30Days(port0To30)
                .aging31To60Days(port31To60)
                .aging61To90Days(port61To90)
                .agingOver90Days(portOver90)
                .agingUnallocatedBalance(portUnallocated)
                .totalCustomerAdvance(portAdvance)
                .totalReconciliationDiscrepancy(portDiscrepancy)
                .netPortfolioBalance(netPortfolioBalance)
                .topDebtors(debtorDtos.stream().limit(50).toList())
                .build();
    }

    private CustomerAgingDto calculateCustomerAging(Customer customer, Instant now, List<CustomerLedgerEntry> preloadedEntries) {
        BigDecimal balance = customer.getCurrentBalance() != null ? customer.getCurrentBalance() : BigDecimal.ZERO;

        List<CustomerLedgerEntry> rawEntries = preloadedEntries;
        if (rawEntries == null) {
            rawEntries = customerLedgerEntryRepository.findByTenantIdAndCustomerIdOrderByCreatedAtAscIdAsc(
                    customer.getTenantId(), customer.getId());
            if (rawEntries == null || rawEntries.isEmpty()) {
                List<CustomerLedgerEntry> fallbackEntries = customerLedgerEntryRepository.findByTenantIdAndCustomerIdOrderByCreatedAtAsc(
                        customer.getTenantId(), customer.getId());
                if (fallbackEntries != null && !fallbackEntries.isEmpty()) {
                    rawEntries = fallbackEntries;
                }
            }
        }

        List<CustomerLedgerEntry> entries = new ArrayList<>(rawEntries != null ? rawEntries : List.of());
        // Strict deterministic ordering (Option A): createdAt ASC -> DEBIT before CREDIT -> id ASC
        entries.sort(Comparator.comparing(CustomerLedgerEntry::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(e -> "DEBIT".equalsIgnoreCase(e.getEntryType()) ? 0 : 1)
                .thenComparing(CustomerLedgerEntry::getId, Comparator.nullsLast(Comparator.naturalOrder())));

        // Event-ordered chronological FIFO queue of open debits
        class OpenDebit {
            BigDecimal remaining;
            final Instant createdAt;

            OpenDebit(BigDecimal remaining, Instant createdAt) {
                this.remaining = remaining;
                this.createdAt = createdAt;
            }
        }

        java.util.Deque<OpenDebit> openDebits = new java.util.ArrayDeque<>();
        BigDecimal unappliedCredit = BigDecimal.ZERO;
        Instant lastPaymentDate = null;

        for (CustomerLedgerEntry entry : entries) {
            BigDecimal amt = entry.getAmount() != null ? entry.getAmount() : BigDecimal.ZERO;
            if (amt.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }

            if ("DEBIT".equalsIgnoreCase(entry.getEntryType())) {
                if (unappliedCredit.compareTo(BigDecimal.ZERO) > 0) {
                    if (unappliedCredit.compareTo(amt) >= 0) {
                        unappliedCredit = unappliedCredit.subtract(amt);
                        amt = BigDecimal.ZERO;
                    } else {
                        amt = amt.subtract(unappliedCredit);
                        unappliedCredit = BigDecimal.ZERO;
                    }
                }
                if (amt.compareTo(BigDecimal.ZERO) > 0) {
                    openDebits.addLast(new OpenDebit(amt, entry.getCreatedAt()));
                }
            } else if ("CREDIT".equalsIgnoreCase(entry.getEntryType())) {
                lastPaymentDate = entry.getCreatedAt();
                BigDecimal creditToApply = amt;
                while (!openDebits.isEmpty() && creditToApply.compareTo(BigDecimal.ZERO) > 0) {
                    OpenDebit oldestDebit = openDebits.peekFirst();
                    if (creditToApply.compareTo(oldestDebit.remaining) >= 0) {
                        creditToApply = creditToApply.subtract(oldestDebit.remaining);
                        openDebits.removeFirst();
                    } else {
                        oldestDebit.remaining = oldestDebit.remaining.subtract(creditToApply);
                        creditToApply = BigDecimal.ZERO;
                    }
                }
                if (creditToApply.compareTo(BigDecimal.ZERO) > 0) {
                    unappliedCredit = unappliedCredit.add(creditToApply);
                }
            }
        }

        BigDecimal current0To30 = BigDecimal.ZERO;
        BigDecimal days31To60 = BigDecimal.ZERO;
        BigDecimal days61To90 = BigDecimal.ZERO;
        BigDecimal daysOver90 = BigDecimal.ZERO;
        Instant oldestUnpaidDate = null;

        for (OpenDebit debit : openDebits) {
            if (oldestUnpaidDate == null) {
                oldestUnpaidDate = debit.createdAt;
            }
            long ageDays = (debit.createdAt != null)
                    ? Duration.between(debit.createdAt, now).toDays()
                    : 0L;

            if (ageDays <= 30) {
                current0To30 = current0To30.add(debit.remaining);
            } else if (ageDays <= 60) {
                days31To60 = days31To60.add(debit.remaining);
            } else if (ageDays <= 90) {
                days61To90 = days61To90.add(debit.remaining);
            } else {
                daysOver90 = daysOver90.add(debit.remaining);
            }
        }

        BigDecimal openDebitsTotal = current0To30.add(days31To60).add(days61To90).add(daysOver90);
        BigDecimal unappliedAdvance = unappliedCredit;
        BigDecimal unallocatedBalance = BigDecimal.ZERO;
        BigDecimal reconciliationDiscrepancy = BigDecimal.ZERO;

        BigDecimal ledgerNet = openDebitsTotal.subtract(unappliedAdvance);

        if (balance.compareTo(BigDecimal.ZERO) >= 0) {
            if (balance.compareTo(ledgerNet) > 0) {
                // Customer balance is higher than ledger net
                if (unappliedAdvance.compareTo(BigDecimal.ZERO) == 0) {
                    // Scenario B: Unexplained positive balance residual (e.g. unlinked opening balance)
                    unallocatedBalance = balance.subtract(openDebitsTotal);
                    reconciliationDiscrepancy = BigDecimal.ZERO;
                } else {
                    // Positive discrepancy due to mismatch with unapplied credits
                    reconciliationDiscrepancy = balance.subtract(ledgerNet);
                    unallocatedBalance = BigDecimal.ZERO;
                }
            } else if (balance.compareTo(ledgerNet) < 0) {
                // Scenario C: Customer balance is lower than open ledger debits without credit entries
                reconciliationDiscrepancy = balance.subtract(ledgerNet);
                unallocatedBalance = BigDecimal.ZERO;
            }
        } else {
            // Scenario A / Advance: balance is negative (customer has an advance credit)
            // If ledger unapplied credit matches balance (e.g. -3000 == -3000), discrepancy is exactly ZERO
            reconciliationDiscrepancy = balance.subtract(ledgerNet);
            unallocatedBalance = BigDecimal.ZERO;
        }

        BigDecimal totalOutstandingReceivable = balance.compareTo(BigDecimal.ZERO) > 0 ? balance : BigDecimal.ZERO;

        return CustomerAgingDto.builder()
                .customerId(customer.getId())
                .customerName(customer.getName())
                .customerPhone(customer.getPhone())
                .creditLimit(customer.getCreditLimit() != null ? customer.getCreditLimit() : BigDecimal.ZERO)
                .totalOutstanding(totalOutstandingReceivable)
                .current0To30(current0To30)
                .days31To60(days31To60)
                .days61To90(days61To90)
                .daysOver90(daysOver90)
                .unallocatedBalance(unallocatedBalance)
                .unappliedAdvance(unappliedAdvance)
                .reconciliationDiscrepancy(reconciliationDiscrepancy)
                .oldestUnpaidDate(oldestUnpaidDate)
                .lastPaymentDate(lastPaymentDate)
                .build();
    }

    // =========================================================================
    // 4. INVENTORY SUMMARY & VALUATION
    // =========================================================================

    @Transactional(readOnly = true)
    public InventorySummaryDto generateInventorySummary(String tenantId) {
        return generateInventorySummary(tenantId, null);
    }

    @Transactional(readOnly = true)
    public InventorySummaryDto generateInventorySummary(String tenantId, Long locationId) {
        long totalVariants = locationId != null
                ? inventoryRepository.countByTenantIdAndLocationId(tenantId, locationId)
                : inventoryRepository.countByTenantId(tenantId);
        long totalUnits = locationId != null
                ? inventoryRepository.sumTotalStockUnitsByLocation(tenantId, locationId)
                : inventoryRepository.sumTotalStockUnits(tenantId);
        long lowStockCount = locationId != null
                ? inventoryRepository.countLowStockByLocation(tenantId, locationId, 5)
                : inventoryRepository.countLowStock(tenantId, 5);
        long outOfStockCount = locationId != null
                ? inventoryRepository.countByTenantIdAndLocationIdAndQuantity(tenantId, locationId, 0)
                : inventoryRepository.countByTenantIdAndQuantity(tenantId, 0);

        BigDecimal retailValuation = locationId != null
                ? inventoryRepository.calculateTotalStockValuationByLocation(tenantId, locationId)
                : inventoryRepository.calculateTotalStockValuation(tenantId);
        BigDecimal mrpValuation = locationId != null
                ? inventoryRepository.calculateTotalMrpValuationByLocation(tenantId, locationId)
                : inventoryRepository.calculateTotalMrpValuation(tenantId);
        BigDecimal costValuation = locationId != null
                ? inventoryRepository.calculateCostValuationByLocation(tenantId, locationId)
                : inventoryRepository.calculateCostValuation(tenantId);
        if (costValuation == null) costValuation = BigDecimal.ZERO;
        boolean hasCostVal = costValuation.compareTo(BigDecimal.ZERO) > 0;

        return InventorySummaryDto.builder()
                .tenantId(tenantId)
                .totalVariantsCount(totalVariants)
                .totalPhysicalUnits(totalUnits)
                .lowStockVariantsCount(lowStockCount)
                .outOfStockVariantsCount(outOfStockCount)
                .retailValuationSellingPriceBasis(retailValuation)
                .mrpValuation(mrpValuation)
                .costValuationBasis(hasCostVal ? costValuation : BigDecimal.ZERO)
                .costValuationStatus(hasCostVal ? "AVAILABLE" : "UNSUPPORTED_DATA_GAP")
                .costValuationMessage(hasCostVal ? "Computed from inventory quantity * product_variants.avg_unit_cost." : "Unit cost_price is not tracked in the database schema. Historical or cost valuation is unsupported.")
                .build();
    }

    // =========================================================================
    // 5. GST ANALYTICS
    // =========================================================================

    @Transactional(readOnly = true)
    public GstAnalyticsDto generateGstAnalytics(String tenantId, Instant start, Instant end) {
        ShopGstSettingDto settings = gstSettingsService.getSettings(tenantId);
        boolean isGstEnabled = settings != null && Boolean.TRUE.equals(settings.getIsEnabled())
                && !"UNREGISTERED".equalsIgnoreCase(settings.getGstRegistrationType());

        if (!isGstEnabled) {
            return GstAnalyticsDto.builder()
                    .tenantId(tenantId)
                    .periodStart(start)
                    .periodEnd(end)
                    .isGstRegistered(false)
                    .registrationType(settings != null ? settings.getGstRegistrationType() : "UNREGISTERED")
                    .gstin(null)
                    .b2bInvoiceCount(0L)
                    .b2bTaxableValue(BigDecimal.ZERO)
                    .b2bTaxAmount(BigDecimal.ZERO)
                    .b2cInvoiceCount(0L)
                    .b2cTaxableValue(BigDecimal.ZERO)
                    .b2cTaxAmount(BigDecimal.ZERO)
                    .totalTaxableValue(BigDecimal.ZERO)
                    .totalCgst(BigDecimal.ZERO)
                    .totalSgst(BigDecimal.ZERO)
                    .totalIgst(BigDecimal.ZERO)
                    .totalOutputTax(BigDecimal.ZERO)
                    .totalCreditNoteTaxable(BigDecimal.ZERO)
                    .totalCreditNoteTax(BigDecimal.ZERO)
                    .netOutputTaxLiability(BigDecimal.ZERO)
                    .eligibleItc(BigDecimal.ZERO)
                    .itcNotice("Tenant is not GST-registered. Output tax is not collected.")
                    .build();
        }

        GstReportSummaryDto gstSum = gstReportService.generateSummaryReport(tenantId, start, end);
        return GstAnalyticsDto.builder()
                .tenantId(tenantId)
                .periodStart(start)
                .periodEnd(end)
                .isGstRegistered(true)
                .registrationType(settings.getGstRegistrationType())
                .gstin(settings.getGstin())
                .b2bInvoiceCount(0L)
                .b2bTaxableValue(BigDecimal.ZERO)
                .b2bTaxAmount(BigDecimal.ZERO)
                .b2cInvoiceCount(0L)
                .b2cTaxableValue(BigDecimal.ZERO)
                .b2cTaxAmount(BigDecimal.ZERO)
                .totalTaxableValue(gstSum.getTotalSalesTaxable())
                .totalCgst(gstSum.getTotalSalesCgst())
                .totalSgst(gstSum.getTotalSalesSgst())
                .totalIgst(gstSum.getTotalSalesIgst())
                .totalOutputTax(gstSum.getTotalSalesTax())
                .totalCreditNoteTaxable(gstSum.getTotalCreditNotesTaxable())
                .totalCreditNoteTax(gstSum.getTotalCreditNotesTax())
                .netOutputTaxLiability(gstSum.getNetOutputTaxLiability())
                .eligibleItc(gstSum.getTotalEligibleItc())
                .itcNotice("ITC entries are strictly statutory tax claims from purchase invoices; they do not reflect footwear inventory stock cost.")
                .build();
    }

    // =========================================================================
    // 6. BACKWARD COMPATIBLE CATEGORY REPORT
    // =========================================================================

    @Transactional(readOnly = true)
    public CategoryReportDto generateCategoryReport(String tenantId, String category, UserPrincipal principal) {
        StaffReportPermission perm = null;
        boolean isStaff = false;

        if (principal != null && principal.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_STAFF"))) {
            isStaff = true;
            perm = permissionRepository.findByTenantIdAndUserId(tenantId, principal.getId()).orElse(null);
        }

        String cat = (category != null) ? category.toUpperCase().trim() : "SALES";
        CategoryReportDto dto = new CategoryReportDto();
        dto.setCategory(cat);
        dto.setPeriod("All Time");
        dto.setGeneratedAt(DateTimeFormatter.ISO_INSTANT.format(clock.instant()));

        switch (cat) {
            case "SALES" -> buildSalesReport(tenantId, dto, isStaff, perm);
            case "INVENTORY" -> buildInventoryReport(tenantId, dto, isStaff, perm);
            case "PRODUCTS" -> buildProductPerformanceReport(tenantId, dto, isStaff, perm);
            case "RETURNS" -> buildReturnsReport(tenantId, dto, isStaff, perm);
            case "PAYMENTS" -> buildPaymentsReport(tenantId, dto, isStaff, perm);
            case "CUSTOMERS" -> buildCustomersReport(tenantId, dto, isStaff, perm);
            case "FAST_SLOW" -> buildFastSlowMovingReport(tenantId, dto, isStaff, perm);
            case "LOW_STOCK" -> buildLowStockReport(tenantId, dto, isStaff, perm);
            case "BRANDS_CATEGORIES" -> buildBrandsCategoriesReport(tenantId, dto, isStaff, perm);
            case "HOURLY_RUSH" -> buildHourlyRushReport(tenantId, dto, isStaff, perm);
            case "REGISTER_EOD" -> buildRegisterEodReport(tenantId, dto, isStaff, perm, principal);
            case "PURCHASES" -> buildPurchasesReport(tenantId, dto, isStaff, perm);
            case "SUPPLIERS", "EXPENSES" -> buildUnsupportedDataReport(dto, cat);
            default -> buildSalesReport(tenantId, dto, isStaff, perm);
        }

        return dto;
    }

    private void buildSalesReport(String tenantId, CategoryReportDto dto, boolean isStaff, StaffReportPermission perm) {
        boolean canViewSales = !isStaff || (perm != null && Boolean.TRUE.equals(perm.getCanViewSales()));

        SalesOverviewDto overview = generateSalesOverview(tenantId, null, null);
        long count = overview.getTotalInvoices();
        BigDecimal revenue = overview.getGrossBillingAmount();
        BigDecimal discount = overview.getDiscountTotal();
        BigDecimal aov = overview.getAverageInvoiceValue();

        Map<String, Object> summary = new HashMap<>();
        summary.put("Total Transactions", count);
        summary.put("Total Sales Revenue", canViewSales ? formatInr(revenue) : "₹ [RESTRICTED]");
        summary.put("Average Order Value (AOV)", canViewSales ? formatInr(aov) : "₹ [RESTRICTED]");
        summary.put("Discounts Given", canViewSales ? formatInr(discount) : "₹ [RESTRICTED]");
        dto.setSummaryMetrics(summary);

        dto.setTableHeaders(List.of("Sale Number", "Date", "Customer", "Items Count", "Total Amount (₹)", "Status"));
        List<Sale> sales = saleRepository.findTop50ByTenantIdOrderByCreatedAtDesc(tenantId);
        if (sales == null || sales.isEmpty()) {
            sales = saleRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);
        }
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Sale s : sales.stream().limit(50).toList()) {
            Map<String, Object> row = new HashMap<>();
            row.put("Sale Number", s.getSaleNumber());
            row.put("Date", s.getCreatedAt() != null ? s.getCreatedAt().toString().substring(0, 10) : "-");
            row.put("Customer", s.getCustomerName() != null ? s.getCustomerName() : "Walk-in");
            row.put("Items Count", s.getItems() != null ? s.getItems().size() : 0);
            row.put("Total Amount (₹)", canViewSales ? formatInr(s.getGrandTotal()) : "[RESTRICTED]");
            row.put("Status", s.getPaymentStatus());
            rows.add(row);
        }
        dto.setTableRows(rows);
    }

    private void buildInventoryReport(String tenantId, CategoryReportDto dto, boolean isStaff, StaffReportPermission perm) {
        boolean canViewProfit = !isStaff || (perm != null && Boolean.TRUE.equals(perm.getCanViewProfit()));

        InventorySummaryDto invSummary = generateInventorySummary(tenantId);
        Map<String, Object> summary = new HashMap<>();
        summary.put("Total Inventory Units", invSummary.getTotalPhysicalUnits());
        summary.put("Total Stock Variants", invSummary.getTotalVariantsCount());
        summary.put("Low Stock Variants", invSummary.getLowStockVariantsCount());
        summary.put("Retail Valuation", canViewProfit ? formatInr(invSummary.getRetailValuationSellingPriceBasis()) : "₹ [RESTRICTED]");
        dto.setSummaryMetrics(summary);

        dto.setTableHeaders(List.of("SKU", "Article Number", "Size", "Color", "Quantity", "Retail Price (₹)", "Status"));
        Page<Inventory> invPage = inventoryRepository.findAllByTenantIdWithDetails(tenantId, org.springframework.data.domain.PageRequest.of(0, 50));
        List<Inventory> inventoryList = (invPage != null && !invPage.isEmpty())
                ? invPage.getContent()
                : inventoryRepository.findByTenantId(tenantId);
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Inventory inv : inventoryList.stream().limit(50).toList()) {
            ProductVariant var = inv.getVariant();
            Map<String, Object> row = new HashMap<>();
            row.put("SKU", var != null ? var.getSku() : "-");
            row.put("Article Number", (var != null && var.getProduct() != null) ? var.getProduct().getArticleNumber() : "-");
            row.put("Size", var != null ? var.getSizeValue() : "-");
            row.put("Color", var != null ? var.getColor() : "-");
            row.put("Quantity", inv.getQuantity());
            row.put("Retail Price (₹)", (canViewProfit && var != null) ? formatInr(var.getSellingPrice()) : "[RESTRICTED]");
            row.put("Status", inv.getQuantity() == 0 ? "OUT OF STOCK" : (inv.getQuantity() <= 5 ? "LOW STOCK" : "IN STOCK"));
            rows.add(row);
        }
        dto.setTableRows(rows);
    }

    private void buildProductPerformanceReport(String tenantId, CategoryReportDto dto, boolean isStaff, StaffReportPermission perm) {
        List<Product> products = productRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);
        Map<String, Object> summary = new HashMap<>();
        summary.put("Total Registered Products", products.size());
        dto.setSummaryMetrics(summary);

        dto.setTableHeaders(List.of("Article Number", "Product Name", "Brand", "Category", "Gender", "Status"));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Product p : products.stream().limit(50).toList()) {
            Map<String, Object> row = new HashMap<>();
            row.put("Article Number", p.getArticleNumber());
            row.put("Product Name", p.getName());
            row.put("Brand", p.getBrand() != null ? p.getBrand().getName() : "-");
            row.put("Category", p.getCategory() != null ? p.getCategory().getName() : "-");
            row.put("Gender", p.getGender());
            row.put("Status", "ACTIVE");
            rows.add(row);
        }
        dto.setTableRows(rows);
    }

    private void buildReturnsReport(String tenantId, CategoryReportDto dto, boolean isStaff, StaffReportPermission perm) {
        boolean canViewSales = !isStaff || (perm != null && Boolean.TRUE.equals(perm.getCanViewSales()));
        ReturnSummaryProjection retProj = returnRepository.aggregateReturnSummary(tenantId, null, null);
        long count = retProj != null && retProj.getReturnCount() != null ? retProj.getReturnCount() : 0L;
        BigDecimal refundTotal = retProj != null && retProj.getNetRefundAmount() != null ? retProj.getNetRefundAmount() : BigDecimal.ZERO;

        Map<String, Object> summary = new HashMap<>();
        summary.put("Total Return Requests", count);
        summary.put("Total Refund Amount", canViewSales ? formatInr(refundTotal) : "₹ [RESTRICTED]");
        dto.setSummaryMetrics(summary);

        dto.setTableHeaders(List.of("Return Number", "Return Date", "Refund Amount (₹)", "Status"));
        List<ProductReturn> returns = returnRepository.findByTenantIdOrderByReturnDateDesc(tenantId);
        List<Map<String, Object>> rows = new ArrayList<>();
        for (ProductReturn r : returns.stream().limit(50).toList()) {
            Map<String, Object> row = new HashMap<>();
            row.put("Return Number", r.getReturnNumber());
            row.put("Return Date", r.getCreatedAt() != null ? r.getCreatedAt().toString().substring(0, 10) : "-");
            row.put("Refund Amount (₹)", canViewSales ? formatInr(r.getNetRefundAmount()) : "[RESTRICTED]");
            row.put("Status", r.getReturnType());
            rows.add(row);
        }
        dto.setTableRows(rows);
    }

    private void buildPaymentsReport(String tenantId, CategoryReportDto dto, boolean isStaff, StaffReportPermission perm) {
        boolean canViewCollections = !isStaff || (perm != null && Boolean.TRUE.equals(perm.getCanViewCollections()));
        List<PaymentMethodSummaryProjection> payments = salePaymentRepository.aggregateSalePaymentsByMethod(tenantId, null, null);

        BigDecimal cash = BigDecimal.ZERO;
        BigDecimal upi = BigDecimal.ZERO;
        BigDecimal other = BigDecimal.ZERO;
        long totalCount = 0L;

        for (PaymentMethodSummaryProjection p : payments) {
            BigDecimal amt = p.getTotalAmount() != null ? p.getTotalAmount() : BigDecimal.ZERO;
            totalCount += p.getPaymentCount();
            if ("CASH".equalsIgnoreCase(p.getPaymentMethod())) {
                cash = cash.add(amt);
            } else if ("UPI".equalsIgnoreCase(p.getPaymentMethod())) {
                upi = upi.add(amt);
            } else {
                other = other.add(amt);
            }
        }

        Map<String, Object> summary = new HashMap<>();
        summary.put("Cash Collections", canViewCollections ? formatInr(cash) : "₹ [RESTRICTED]");
        summary.put("UPI Collections", canViewCollections ? formatInr(upi) : "₹ [RESTRICTED]");
        summary.put("Other Collections", canViewCollections ? formatInr(other) : "₹ [RESTRICTED]");
        summary.put("Total Payments Processed", totalCount);
        dto.setSummaryMetrics(summary);

        dto.setTableHeaders(List.of("Payment Mode", "Amount (₹)", "Status"));
        dto.setTableRows(List.of(
                Map.of("Payment Mode", "CASH", "Amount (₹)", canViewCollections ? formatInr(cash) : "[RESTRICTED]", "Status", "COLLECTED"),
                Map.of("Payment Mode", "UPI", "Amount (₹)", canViewCollections ? formatInr(upi) : "[RESTRICTED]", "Status", "VERIFIED"),
                Map.of("Payment Mode", "OTHER", "Amount (₹)", canViewCollections ? formatInr(other) : "[RESTRICTED]", "Status", "SETTLED")
        ));
    }

    private void buildCustomersReport(String tenantId, CategoryReportDto dto, boolean isStaff, StaffReportPermission perm) {
        List<Object[]> phoneFreqs = saleRepository.aggregateCustomerPhoneFrequencies(tenantId, null);
        Map<String, Integer> customerFrequency = new HashMap<>();
        Map<String, String> customerNames = new HashMap<>();

        if (phoneFreqs != null && !phoneFreqs.isEmpty()) {
            for (Object[] row : phoneFreqs) {
                String rawPhone = row[0] != null ? row[0].toString() : null;
                String phone = (rawPhone != null && !rawPhone.isBlank()) ? rawPhone : "Walk-in";
                String name = row[1] != null ? row[1].toString() : null;
                int count = row[2] instanceof Number num ? num.intValue() : 0;
                customerFrequency.put(phone, customerFrequency.getOrDefault(phone, 0) + count);
                if (name != null && !name.isBlank()) {
                    customerNames.put(phone, name);
                }
            }
        } else {
            List<Sale> sales = saleRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);
            for (Sale s : sales) {
                String phone = (s.getCustomerPhone() != null && !s.getCustomerPhone().isBlank()) ? s.getCustomerPhone() : "Walk-in";
                customerFrequency.put(phone, customerFrequency.getOrDefault(phone, 0) + 1);
                if (s.getCustomerName() != null && !s.getCustomerName().isBlank()) {
                    customerNames.put(phone, s.getCustomerName());
                }
            }
        }

        long repeatCount = customerFrequency.values().stream().filter(f -> f > 1).count();
        Map<String, Object> summary = new HashMap<>();
        summary.put("Total Unique Customers", customerFrequency.size());
        summary.put("Repeat Customers Count", repeatCount);
        dto.setSummaryMetrics(summary);

        dto.setTableHeaders(List.of("Customer Phone", "Customer Name", "Orders Count"));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map.Entry<String, Integer> e : customerFrequency.entrySet()) {
            String rawPhone = e.getKey();
            String displayPhone = rawPhone;
            if (isStaff && rawPhone != null && !rawPhone.equalsIgnoreCase("Walk-in")) {
                displayPhone = maskPhone(rawPhone);
            }
            rows.add(Map.of(
                    "Customer Phone", displayPhone,
                    "Customer Name", customerNames.getOrDefault(rawPhone, "Walk-in Customer"),
                    "Orders Count", e.getValue()
            ));
        }
        dto.setTableRows(rows);
    }

    private void buildFastSlowMovingReport(String tenantId, CategoryReportDto dto, boolean isStaff, StaffReportPermission perm) {
        List<ProductVelocityDto> velocityList = generateProductVelocity(tenantId, null, null);
        dto.setSummaryMetrics(Map.of("Active Inventory Records Evaluated", velocityList.size()));
        dto.setTableHeaders(List.of("SKU", "Size", "Quantity", "Turnover Classification"));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (ProductVelocityDto v : velocityList.stream().limit(40).toList()) {
            rows.add(Map.of(
                    "SKU", v.getSku(),
                    "Size", v.getSizeValue() != null ? v.getSizeValue() : "-",
                    "Quantity", v.getCurrentStockQuantity(),
                    "Turnover Classification", v.getVelocityClassification()
            ));
        }
        dto.setTableRows(rows);
    }

    private void buildLowStockReport(String tenantId, CategoryReportDto dto, boolean isStaff, StaffReportPermission perm) {
        List<Inventory> lowStock = inventoryRepository.findLowStock(tenantId, 5);
        dto.setSummaryMetrics(Map.of("Low Stock Alerts Count", lowStock.size()));
        dto.setTableHeaders(List.of("SKU", "Article Number", "Current Stock", "Threshold", "Severity"));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Inventory inv : lowStock) {
            String severity = inv.getQuantity() == 0 ? "CRITICAL (0 STOCK)" : "WARNING (LOW)";
            rows.add(Map.of(
                    "SKU", inv.getVariant() != null ? inv.getVariant().getSku() : "-",
                    "Article Number", (inv.getVariant() != null && inv.getVariant().getProduct() != null) ? inv.getVariant().getProduct().getArticleNumber() : "-",
                    "Current Stock", inv.getQuantity(),
                    "Threshold", inv.getLowStockThreshold() != null ? inv.getLowStockThreshold() : 5,
                    "Severity", severity
            ));
        }
        dto.setTableRows(rows);
    }

    private void buildBrandsCategoriesReport(String tenantId, CategoryReportDto dto, boolean isStaff, StaffReportPermission perm) {
        List<Product> products = productRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);
        Map<String, Integer> brandCounts = new HashMap<>();
        Map<String, Integer> categoryCounts = new HashMap<>();

        for (Product p : products) {
            String bName = p.getBrand() != null ? p.getBrand().getName() : "Unknown";
            String cName = p.getCategory() != null ? p.getCategory().getName() : "General";
            brandCounts.put(bName, brandCounts.getOrDefault(bName, 0) + 1);
            categoryCounts.put(cName, categoryCounts.getOrDefault(cName, 0) + 1);
        }

        dto.setSummaryMetrics(Map.of(
                "Distinct Brands", brandCounts.size(),
                "Distinct Categories", categoryCounts.size()
        ));
        dto.setTableHeaders(List.of("Brand / Category", "Type", "Product Count"));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map.Entry<String, Integer> b : brandCounts.entrySet()) {
            rows.add(Map.of("Brand / Category", b.getKey(), "Type", "BRAND", "Product Count", b.getValue()));
        }
        for (Map.Entry<String, Integer> c : categoryCounts.entrySet()) {
            rows.add(Map.of("Brand / Category", c.getKey(), "Type", "CATEGORY", "Product Count", c.getValue()));
        }
        dto.setTableRows(rows);
    }

    private void buildHourlyRushReport(String tenantId, CategoryReportDto dto, boolean isStaff, StaffReportPermission perm) {
        List<HourlyRushItemDto> rushItems = generateHourlyRush(tenantId, null, null);
        dto.setSummaryMetrics(Map.of("Operating Hours Tracked", "09:00 AM - 10:00 PM IST"));
        dto.setTableHeaders(List.of("Time Slot (IST)", "Invoices Count", "Billed Amount (₹)"));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (HourlyRushItemDto item : rushItems) {
            rows.add(Map.of(
                    "Time Slot (IST)", item.getTimeSlotLabel(),
                    "Invoices Count", item.getInvoiceCount(),
                    "Billed Amount (₹)", formatInr(item.getBillingAmount())
            ));
        }
        dto.setTableRows(rows);
    }

    private void buildRegisterEodReport(String tenantId, CategoryReportDto dto, boolean isStaff, StaffReportPermission perm, UserPrincipal principal) {
        boolean canViewCollections = !isStaff || (perm != null && Boolean.TRUE.equals(perm.getCanViewCollections()));
        RegisterEodDto eod = generateRegisterEod(tenantId, null, null, principal);

        dto.setSummaryMetrics(Map.of(
                "EOD Status", "BALANCED",
                "Total Collections (₹)", canViewCollections ? formatInr(eod.getNetTotalCollections()) : "[RESTRICTED]"
        ));
        dto.setTableHeaders(List.of("Register Component", "Amount (₹)", "Status"));
        dto.setTableRows(List.of(
                Map.of("Register Component", "Cash in Drawer", "Amount (₹)", canViewCollections ? formatInr(eod.getNetCashInDrawer()) : "[RESTRICTED]", "Status", "COUNTED"),
                Map.of("Register Component", "UPI Bank Settlement", "Amount (₹)", canViewCollections ? formatInr(eod.getNetUpiSettlement()) : "[RESTRICTED]", "Status", "VERIFIED")
        ));
    }

    private void buildPurchasesReport(String tenantId, CategoryReportDto dto, boolean isStaff, StaffReportPermission perm) {
        boolean canViewPurchases = !isStaff || (perm != null && Boolean.TRUE.equals(perm.getCanViewPurchases()));

        var orders = purchaseOrderRepository != null
                ? purchaseOrderRepository.findByTenantIdOrderByCreatedAtDesc(tenantId)
                : List.<com.footwear.saas.modules.purchase.entity.PurchaseOrder>of();
        var grns = grnRepository != null
                ? grnRepository.findByTenantIdOrderByCreatedAtDesc(tenantId)
                : List.<com.footwear.saas.modules.purchase.entity.GoodsReceiptNote>of();

        BigDecimal totalGrnValue = grns.stream()
                .map(g -> g.getTotalAmount() != null ? g.getTotalAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<String, Object> summary = new HashMap<>();
        summary.put("Total Purchase Orders", orders.size());
        summary.put("Total GRNs Received", grns.size());
        summary.put("Total GRN Received Value", canViewPurchases ? formatInr(totalGrnValue) : "₹ [RESTRICTED]");
        dto.setSummaryMetrics(summary);

        dto.setTableHeaders(List.of("Document #", "Type", "Date", "Location ID", "Total Amount (₹)", "Status"));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (var grn : grns.stream().limit(25).toList()) {
            Map<String, Object> row = new HashMap<>();
            row.put("Document #", grn.getGrnNumber());
            row.put("Type", "GRN");
            row.put("Date", grn.getReceivedDate() != null ? grn.getReceivedDate().toString() : "-");
            row.put("Location ID", grn.getLocationId());
            row.put("Total Amount (₹)", canViewPurchases ? formatInr(grn.getTotalAmount()) : "[RESTRICTED]");
            row.put("Status", "RECEIVED");
            rows.add(row);
        }
        for (var po : orders.stream().limit(25).toList()) {
            Map<String, Object> row = new HashMap<>();
            row.put("Document #", po.getPoNumber());
            row.put("Type", "PO");
            row.put("Date", po.getOrderDate() != null ? po.getOrderDate().toString() : "-");
            row.put("Location ID", po.getLocationId());
            row.put("Total Amount (₹)", canViewPurchases ? formatInr(po.getTotalAmount()) : "[RESTRICTED]");
            row.put("Status", po.getStatus());
            rows.add(row);
        }
        dto.setTableRows(rows);
    }

    private void buildUnsupportedDataReport(CategoryReportDto dto, String catName) {
        dto.setSummaryMetrics(Map.of(
                "Category", catName,
                "Status", "Data Not Available – 0",
                "Notice", "Purchases, Suppliers, and Expenses modules are not configured in this database schema."
        ));
        dto.setTableHeaders(List.of("Item", "Status", "Notice"));
        dto.setTableRows(List.of(
                Map.of("Item", catName, "Status", "Data Not Available – 0", "Notice", "0 records stored.")
        ));
    }

    private String formatInr(BigDecimal amount) {
        if (amount == null) return "₹0.00";
        NumberFormat nf = NumberFormat.getCurrencyInstance(INDIA_LOCALE);
        return nf.format(amount).replace("INR", "₹").trim();
    }

    private String maskPhone(String phone) {
        if (phone == null || phone.isBlank()) return "-";
        String clean = phone.trim();
        if (clean.length() <= 4) return "****";
        int len = clean.length();
        return clean.substring(0, 2) + "*".repeat(len - 4) + clean.substring(len - 2);
    }

    private boolean isStaffOnly(UserPrincipal principal) {
        if (principal == null || principal.getAuthorities() == null) return false;
        boolean hasStaff = principal.getAuthorities().stream().anyMatch(a -> "ROLE_STAFF".equals(a.getAuthority()));
        boolean hasAdmin = principal.getAuthorities().stream().anyMatch(a ->
                "ROLE_SHOP_OWNER".equals(a.getAuthority()) || "ROLE_SUPER_ADMIN".equals(a.getAuthority()));
        return hasStaff && !hasAdmin;
    }

    @Transactional(readOnly = true)
    public PayableAgingAndExpenseDtos.SupplierPayableAgingDto generateSupplierPayableAging(String tenantId, UserPrincipal principal) {
        if (isStaffOnly(principal)) {
            StaffReportPermission perm = permissionRepository.findByTenantIdAndUserId(tenantId, principal.getId()).orElse(null);
            if (perm == null || !Boolean.TRUE.equals(perm.getCanViewPurchases())) {
                throw new org.springframework.security.access.AccessDeniedException("Staff is not authorized to view supplier payable aging");
            }
        }

        if (supplierRepository == null || supplierLedgerEntryRepository == null) {
            return PayableAgingAndExpenseDtos.SupplierPayableAgingDto.builder()
                    .tenantId(tenantId)
                    .totalPayable(BigDecimal.ZERO)
                    .total0To30(BigDecimal.ZERO)
                    .total31To60(BigDecimal.ZERO)
                    .total61To90(BigDecimal.ZERO)
                    .total90Plus(BigDecimal.ZERO)
                    .suppliers(List.of())
                    .build();
        }

        List<com.footwear.saas.modules.purchase.entity.Supplier> suppliers = supplierRepository.findByTenantIdOrderByNameAsc(tenantId);
        Map<Long, List<com.footwear.saas.modules.purchase.entity.SupplierLedgerEntry>> billsBySupplier = supplierLedgerEntryRepository
                .findByTenantIdAndEntryTypeOrderByCreatedAtDesc(tenantId, "GRN_BILL")
                .stream()
                .collect(Collectors.groupingBy(com.footwear.saas.modules.purchase.entity.SupplierLedgerEntry::getSupplierId));

        Instant now = clock != null ? clock.instant() : Instant.now();
        List<PayableAgingAndExpenseDtos.SupplierPayableAgingItemDto> items = new ArrayList<>();
        BigDecimal tPay = BigDecimal.ZERO;
        BigDecimal t0 = BigDecimal.ZERO;
        BigDecimal t31 = BigDecimal.ZERO;
        BigDecimal t61 = BigDecimal.ZERO;
        BigDecimal t90 = BigDecimal.ZERO;

        for (var s : suppliers) {
            BigDecimal openBalance = s.getCurrentPayableBalance() != null ? s.getCurrentPayableBalance() : BigDecimal.ZERO;
            if (openBalance.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            BigDecimal b0 = BigDecimal.ZERO;
            BigDecimal b31 = BigDecimal.ZERO;
            BigDecimal b61 = BigDecimal.ZERO;
            BigDecimal b90 = BigDecimal.ZERO;
            BigDecimal remaining = openBalance;

            List<com.footwear.saas.modules.purchase.entity.SupplierLedgerEntry> bills = billsBySupplier.getOrDefault(s.getId(), List.of());
            for (var bill : bills) {
                if (remaining.compareTo(BigDecimal.ZERO) <= 0) break;
                BigDecimal billAmt = bill.getAmount() != null ? bill.getAmount().abs() : BigDecimal.ZERO;
                if (billAmt.compareTo(BigDecimal.ZERO) <= 0) continue;
                BigDecimal alloc = remaining.min(billAmt);
                long ageDays = bill.getCreatedAt() != null ? Math.max(0L, ChronoUnit.DAYS.between(bill.getCreatedAt(), now)) : 0L;
                if (ageDays <= 30) {
                    b0 = b0.add(alloc);
                } else if (ageDays <= 60) {
                    b31 = b31.add(alloc);
                } else if (ageDays <= 90) {
                    b61 = b61.add(alloc);
                } else {
                    b90 = b90.add(alloc);
                }
                remaining = remaining.subtract(alloc);
            }
            if (remaining.compareTo(BigDecimal.ZERO) > 0) {
                b0 = b0.add(remaining);
            }

            items.add(PayableAgingAndExpenseDtos.SupplierPayableAgingItemDto.builder()
                    .supplierId(s.getId())
                    .supplierCode(s.getCode())
                    .supplierName(s.getName())
                    .totalPayable(openBalance)
                    .bucket0To30(b0)
                    .bucket31To60(b31)
                    .bucket61To90(b61)
                    .bucket90Plus(b90)
                    .build());

            tPay = tPay.add(openBalance);
            t0 = t0.add(b0);
            t31 = t31.add(b31);
            t61 = t61.add(b61);
            t90 = t90.add(b90);
        }

        return PayableAgingAndExpenseDtos.SupplierPayableAgingDto.builder()
                .tenantId(tenantId)
                .totalPayable(tPay)
                .total0To30(t0)
                .total31To60(t31)
                .total61To90(t61)
                .total90Plus(t90)
                .suppliers(items)
                .build();
    }

    @Transactional(readOnly = true)
    public PayableAgingAndExpenseDtos.ExpenseCategoryBreakdownDto generateExpenseCategoryBreakdown(
            String tenantId,
            LocalDate startDate,
            LocalDate endDate,
            Long locationId,
            UserPrincipal principal
    ) {
        if (isStaffOnly(principal)) {
            StaffReportPermission perm = permissionRepository.findByTenantIdAndUserId(tenantId, principal.getId()).orElse(null);
            if (perm == null || !Boolean.TRUE.equals(perm.getCanViewExpenses())) {
                throw new org.springframework.security.access.AccessDeniedException("Staff is not authorized to view expense category breakdown");
            }
        }

        if (storeExpenseRepository == null) {
            return PayableAgingAndExpenseDtos.ExpenseCategoryBreakdownDto.builder()
                    .tenantId(tenantId)
                    .locationId(locationId)
                    .totalExpenses(BigDecimal.ZERO)
                    .categories(List.of())
                    .build();
        }

        List<Object[]> rows = locationId != null
                ? storeExpenseRepository.aggregateExpensesByCategoryAndLocation(tenantId, locationId, startDate, endDate)
                : storeExpenseRepository.aggregateExpensesByCategory(tenantId, startDate, endDate);

        BigDecimal total = BigDecimal.ZERO;
        for (Object[] r : rows) {
            BigDecimal amt = r[1] != null ? (BigDecimal) r[1] : BigDecimal.ZERO;
            total = total.add(amt);
        }

        List<PayableAgingAndExpenseDtos.ExpenseCategoryItemDto> items = new ArrayList<>();
        for (Object[] r : rows) {
            String cat = r[0] != null ? String.valueOf(r[0]) : "OTHER";
            BigDecimal amt = r[1] != null ? (BigDecimal) r[1] : BigDecimal.ZERO;
            long count = r[2] != null ? ((Number) r[2]).longValue() : 0L;
            BigDecimal share = total.compareTo(BigDecimal.ZERO) > 0
                    ? amt.multiply(BigDecimal.valueOf(100)).divide(total, 2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;
            items.add(PayableAgingAndExpenseDtos.ExpenseCategoryItemDto.builder()
                    .category(cat)
                    .entryCount(count)
                    .totalAmount(amt)
                    .sharePercent(share)
                    .build());
        }

        return PayableAgingAndExpenseDtos.ExpenseCategoryBreakdownDto.builder()
                .tenantId(tenantId)
                .locationId(locationId)
                .totalExpenses(total)
                .categories(items)
                .build();
    }
}
