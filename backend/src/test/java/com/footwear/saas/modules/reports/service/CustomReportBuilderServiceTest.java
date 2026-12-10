package com.footwear.saas.modules.reports.service;

import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.reports.dto.*;
import com.footwear.saas.modules.reports.entity.StaffReportPermission;
import com.footwear.saas.modules.reports.repository.CustomReportRepository;
import com.footwear.saas.modules.reports.repository.CustomReportRepository.AggregateRow;
import com.footwear.saas.modules.reports.repository.StaffReportPermissionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CustomReportBuilderServiceTest {

    private static final String TENANT_ID = "tenant-custom-1";
    private static final ZoneId ASIA_KOLKATA = ZoneId.of("Asia/Kolkata");
    private static final Instant FIXED_NOW = Instant.parse("2026-11-28T10:00:00Z");

    @Mock
    private CustomReportRepository customReportRepository;

    @Mock
    private StaffReportPermissionRepository permissionRepository;

    private Clock fixedClock;
    private CustomReportBuilderService service;

    private UserPrincipal ownerPrincipal;
    private UserPrincipal staffPrincipal;

    @BeforeEach
    void setUp() {
        fixedClock = Clock.fixed(FIXED_NOW, ASIA_KOLKATA);
        service = new CustomReportBuilderService(customReportRepository, permissionRepository, fixedClock);

        ownerPrincipal = new UserPrincipal(
                1L,
                TENANT_ID,
                "owner_user",
                "owner@store.com",
                "hash",
                true,
                true,
                Set.of(new SimpleGrantedAuthority("ROLE_SHOP_OWNER"))
        );

        staffPrincipal = new UserPrincipal(
                2L,
                TENANT_ID,
                "staff_user",
                "staff@store.com",
                "hash",
                true,
                true,
                Set.of(new SimpleGrantedAuthority("ROLE_STAFF"))
        );
    }

    // =========================================================================
    // 1. DIMENSION VALIDATION TESTS
    // =========================================================================

    @Test
    @DisplayName("Dimensions: Single dimension parses and validates accurately")
    void testDimensionParsing_SingleDimension_Success() {
        List<CustomReportDimension> dims = service.parseAndValidateDimensions(List.of("DATE"));
        assertThat(dims).containsExactly(CustomReportDimension.DATE);

        List<CustomReportDimension> brandDims = service.parseAndValidateDimensions(List.of("BRAND"));
        assertThat(brandDims).containsExactly(CustomReportDimension.BRAND);

        List<CustomReportDimension> payDims = service.parseAndValidateDimensions(List.of("PAYMENT_MODE"));
        assertThat(payDims).containsExactly(CustomReportDimension.PAYMENT_MODE);
    }

    @Test
    @DisplayName("Dimensions: Supported two-dimension pairs validate successfully")
    void testDimensionParsing_SupportedPairs_Success() {
        assertThat(service.parseAndValidateDimensions(List.of("DATE", "BRAND")))
                .containsExactly(CustomReportDimension.DATE, CustomReportDimension.BRAND);

        assertThat(service.parseAndValidateDimensions(List.of("BRAND", "CATEGORY")))
                .containsExactly(CustomReportDimension.BRAND, CustomReportDimension.CATEGORY);

        assertThat(service.parseAndValidateDimensions(List.of("DATE", "SALESPERSON")))
                .containsExactly(CustomReportDimension.DATE, CustomReportDimension.SALESPERSON);

        assertThat(service.parseAndValidateDimensions(List.of("DATE", "PAYMENT_MODE")))
                .containsExactly(CustomReportDimension.DATE, CustomReportDimension.PAYMENT_MODE);
    }

    @Test
    @DisplayName("Dimensions: Selecting more than 2 dimensions is strictly rejected")
    void testDimensionParsing_MaxTwoDimensions_ThrowsException() {
        assertThatThrownBy(() -> service.parseAndValidateDimensions(List.of("DATE", "BRAND", "CATEGORY")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Maximum of 2 dimensions");
    }

    @Test
    @DisplayName("Dimensions: Incompatible pairs (e.g. BRAND + PAYMENT_MODE) are strictly rejected")
    void testDimensionValidation_IncompatibleTenderAndMerchandise_ThrowsException() {
        assertThatThrownBy(() -> service.parseAndValidateDimensions(List.of("BRAND", "PAYMENT_MODE")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unsupported dimension combination")
                .hasMessageContaining("Tender payment modes cannot be partitioned");

        assertThatThrownBy(() -> service.parseAndValidateDimensions(List.of("CATEGORY", "PAYMENT_MODE")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unsupported dimension combination");
    }

    // =========================================================================
    // 2. METRIC COMPATIBILITY TESTS
    // =========================================================================

    @Test
    @DisplayName("Metrics: PAYMENT_MODE allows only COLLECTIONS and INVOICE_COUNT")
    void testMetricCompatibility_PaymentMode_AllowsOnlyCollectionsAndInvoices() {
        Set<CustomReportMetric> metrics = service.parseAndValidateMetrics(
                List.of("COLLECTIONS", "INVOICE_COUNT"),
                List.of(CustomReportDimension.PAYMENT_MODE)
        );
        assertThat(metrics).containsExactlyInAnyOrder(CustomReportMetric.COLLECTIONS, CustomReportMetric.INVOICE_COUNT);
    }

    @Test
    @DisplayName("Metrics: Requesting GROSS_BILLING on PAYMENT_MODE is rejected")
    void testMetricCompatibility_PaymentMode_RejectsGrossBilling() {
        assertThatThrownBy(() -> service.parseAndValidateMetrics(
                List.of("GROSS_BILLING"),
                List.of(CustomReportDimension.PAYMENT_MODE)
        ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("incompatible with PAYMENT_MODE");
    }

    @Test
    @DisplayName("Metrics: Requesting TAX_AMOUNT or DUE_AMOUNT on BRAND/CATEGORY is rejected")
    void testMetricCompatibility_Brand_RejectsTaxesAndDueAmount() {
        assertThatThrownBy(() -> service.parseAndValidateMetrics(
                List.of("TAX_AMOUNT"),
                List.of(CustomReportDimension.BRAND)
        ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("incompatible with BRAND / CATEGORY");

        assertThatThrownBy(() -> service.parseAndValidateMetrics(
                List.of("DUE_AMOUNT"),
                List.of(CustomReportDimension.CATEGORY)
        ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("incompatible with BRAND / CATEGORY");

        assertThatThrownBy(() -> service.parseAndValidateMetrics(
                List.of("DISCOUNT_AMOUNT"),
                List.of(CustomReportDimension.BRAND)
        ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ITEM_DISCOUNT_AMOUNT");

        assertThatThrownBy(() -> service.parseAndValidateMetrics(
                List.of("NET_BILLING"),
                List.of(CustomReportDimension.CATEGORY)
        ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ITEM_NET_SALES");

        Set<CustomReportMetric> validBrandMetrics = service.parseAndValidateMetrics(
                List.of("INVOICE_COUNT", "UNITS_SOLD", "GROSS_BILLING", "ITEM_DISCOUNT_AMOUNT", "ITEM_NET_SALES"),
                List.of(CustomReportDimension.BRAND)
        );
        assertThat(validBrandMetrics).containsExactlyInAnyOrder(
                CustomReportMetric.INVOICE_COUNT,
                CustomReportMetric.UNITS_SOLD,
                CustomReportMetric.GROSS_BILLING,
                CustomReportMetric.ITEM_DISCOUNT_AMOUNT,
                CustomReportMetric.ITEM_NET_SALES
        );
    }

    @Test
    @DisplayName("Metrics: Requesting ITEM_DISCOUNT_AMOUNT or ITEM_NET_SALES on DATE is rejected")
    void testMetricCompatibility_Date_RejectsItemScopedMetrics() {
        assertThatThrownBy(() -> service.parseAndValidateMetrics(
                List.of("ITEM_DISCOUNT_AMOUNT"),
                List.of(CustomReportDimension.DATE)
        ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("only supported with BRAND or CATEGORY");

        assertThatThrownBy(() -> service.parseAndValidateMetrics(
                List.of("ITEM_NET_SALES"),
                List.of(CustomReportDimension.SALESPERSON)
        ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("only supported with BRAND or CATEGORY");
    }

    // =========================================================================
    // 3. DATE BOUNDARIES & ASIA/KOLKATA TESTS
    // =========================================================================

    @Test
    @DisplayName("Date Boundaries: Presets compute half-open boundaries in Asia/Kolkata")
    void testDateBoundaries_Presets_AsiaKolkata() {
        CustomReportQueryDto query = CustomReportQueryDto.builder()
                .dateRange("TODAY")
                .build();

        var b = service.computeDateBoundaries(query);
        assertThat(b.startDisplay()).isEqualTo("2026-11-28");
        assertThat(b.endDisplay()).isEqualTo("2026-11-28");
        assertThat(b.startInstant()).isBefore(b.endInstant());
    }

    @Test
    @DisplayName("Date Boundaries: Reversed custom dates are rejected")
    void testDateBoundaries_ReversedDates_ThrowsException() {
        CustomReportQueryDto query = CustomReportQueryDto.builder()
                .startDate(LocalDate.of(2026, 11, 28))
                .endDate(LocalDate.of(2026, 11, 10))
                .build();

        assertThatThrownBy(() -> service.computeDateBoundaries(query))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("must be before or equal to");
    }

    // =========================================================================
    // 4. SECURITY & STAFF RBAC TESTS
    // =========================================================================

    @Test
    @DisplayName("Security: Staff without canCreateCustom is rejected with AccessDeniedException")
    void testStaffPermission_WithoutCanCreateCustom_AccessDenied() {
        when(permissionRepository.findByTenantIdAndUserId(TENANT_ID, 2L))
                .thenReturn(Optional.of(StaffReportPermission.builder()
                        .tenantId(TENANT_ID)
                        .userId(2L)
                        .canCreateCustom(false)
                        .build()));

        CustomReportQueryDto query = CustomReportQueryDto.builder().build();

        assertThatThrownBy(() -> service.runCustomReport(TENANT_ID, query, staffPrincipal))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Staff does not have permission to build custom reports");
    }

    @Test
    @DisplayName("Security: Staff without canExport is rejected during export validation")
    void testStaffPermission_WithoutCanExport_AccessDenied() {
        when(permissionRepository.findByTenantIdAndUserId(TENANT_ID, 2L))
                .thenReturn(Optional.of(StaffReportPermission.builder()
                        .tenantId(TENANT_ID)
                        .userId(2L)
                        .canExport(false)
                        .build()));

        assertThatThrownBy(() -> service.validateExportAccess(TENANT_ID, staffPrincipal))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Staff does not have permission to export reports");
    }

    // =========================================================================
    // 5. END-TO-END EXECUTION & TOTALS TESTS
    // =========================================================================

    @Test
    @DisplayName("Execution: Aggregate rows are sorted, paginated, and summarized with safe totals")
    void testRunCustomReport_Success_PaginationAndTotals() {
        AggregateRow row1 = new AggregateRow();
        row1.setDimension("Date", "2026-11-26");
        row1.setMetric(CustomReportMetric.INVOICE_COUNT, 3L);
        row1.setMetric(CustomReportMetric.NET_BILLING, new BigDecimal("4500.00"));
        row1.setMetric(CustomReportMetric.UNITS_SOLD, 5L);

        AggregateRow row2 = new AggregateRow();
        row2.setDimension("Date", "2026-11-27");
        row2.setMetric(CustomReportMetric.INVOICE_COUNT, 2L);
        row2.setMetric(CustomReportMetric.NET_BILLING, new BigDecimal("3200.00"));
        row2.setMetric(CustomReportMetric.UNITS_SOLD, 3L);

        when(customReportRepository.executeAggregation(any(), any(), any(), any(), any(), any()))
                .thenReturn(new ArrayList<>(List.of(row1, row2)));

        CustomReportQueryDto query = CustomReportQueryDto.builder()
                .dimensions(List.of("DATE"))
                .metrics(List.of("INVOICE_COUNT", "NET_BILLING", "UNITS_SOLD"))
                .dateRange("LAST_7_DAYS")
                .dateGrouping("DAY")
                .sortBy("Date")
                .sortDirection("DESC")
                .page(0)
                .size(10)
                .build();

        CustomReportResultDto result = service.runCustomReport(TENANT_ID, query, ownerPrincipal);

        assertThat(result).isNotNull();
        assertThat(result.getHeaders()).contains("Date", "Completed Invoice Count", "Net Billing Amount", "Units Sold");
        assertThat(result.getRows()).hasSize(2);
        // Sorted DESC by Date
        assertThat(result.getRows().get(0).get("Date")).isEqualTo("2026-11-27");
        assertThat(result.getRows().get(1).get("Date")).isEqualTo("2026-11-26");

        // Summary Totals
        assertThat(result.getSummaryTotals().get("Completed Invoice Count")).isEqualTo(5L);
        assertThat(result.getSummaryTotals().get("Units Sold")).isEqualTo(8L);
        assertThat(result.getSummaryTotals().get("Net Billing Amount")).isEqualTo("₹7,700.00");

        // Excel export
        byte[] excel = service.exportReportToExcel(result);
        assertThat(excel).isNotEmpty();
    }

    // =========================================================================
    // 6. DEDICATED EXPORT PAGINATION & CEILING TESTS
    // =========================================================================

    private List<AggregateRow> buildAggregateRows(int count) {
        List<AggregateRow> rows = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            AggregateRow r = new AggregateRow();
            r.setDimension("Date", String.format("2026-%02d-%02d", (i / 28) % 12 + 1, (i % 28) + 1));
            r.setMetric(CustomReportMetric.INVOICE_COUNT, 1L);
            r.setMetric(CustomReportMetric.NET_BILLING, new BigDecimal("100.00"));
            rows.add(r);
        }
        return rows;
    }

    @Test
    @DisplayName("Export Path: Supports 0, 1, 200, 201, and 10,000 rows independently of preview pagination")
    void testExportPath_RowBoundariesAndPaginationIndependence() {
        CustomReportQueryDto queryWithSmallPreviewPage = CustomReportQueryDto.builder()
                .dimensions(List.of("DATE"))
                .metrics(List.of("INVOICE_COUNT", "NET_BILLING"))
                .dateRange("LAST_30_DAYS")
                .page(1)
                .size(10)
                .build();

        // 0 rows (empty export)
        when(customReportRepository.executeAggregation(any(), any(), any(), any(), any(), any(), eq(10_001)))
                .thenReturn(buildAggregateRows(0));
        CustomReportResultDto emptyExport = service.runCustomReportForExport(TENANT_ID, queryWithSmallPreviewPage, ownerPrincipal);
        assertThat(emptyExport.getRows()).isEmpty();
        assertThat(emptyExport.getTotalRows()).isZero();

        // 1 row export
        when(customReportRepository.executeAggregation(any(), any(), any(), any(), any(), any(), eq(10_001)))
                .thenReturn(buildAggregateRows(1));
        CustomReportResultDto oneRowExport = service.runCustomReportForExport(TENANT_ID, queryWithSmallPreviewPage, ownerPrincipal);
        assertThat(oneRowExport.getRows()).hasSize(1);

        // 200 row export
        when(customReportRepository.executeAggregation(any(), any(), any(), any(), any(), any(), eq(10_001)))
                .thenReturn(buildAggregateRows(200));
        CustomReportResultDto twoHundredExport = service.runCustomReportForExport(TENANT_ID, queryWithSmallPreviewPage, ownerPrincipal);
        assertThat(twoHundredExport.getRows()).hasSize(200);

        // 201 row export: preview clamps to MAX_PAGE_SIZE (200), export returns all 201
        when(customReportRepository.executeAggregation(any(), any(), any(), any(), any(), any()))
                .thenReturn(buildAggregateRows(201));
        when(customReportRepository.executeAggregation(any(), any(), any(), any(), any(), any(), eq(10_001)))
                .thenReturn(buildAggregateRows(201));
        CustomReportQueryDto maxPreviewQuery = CustomReportQueryDto.builder()
                .dimensions(List.of("DATE"))
                .metrics(List.of("INVOICE_COUNT", "NET_BILLING"))
                .dateRange("LAST_30_DAYS")
                .page(0)
                .size(500)
                .build();
        CustomReportResultDto previewResult = service.runCustomReport(TENANT_ID, maxPreviewQuery, ownerPrincipal);
        assertThat(previewResult.getRows()).hasSize(200);
        assertThat(previewResult.getTotalRows()).isEqualTo(201);

        CustomReportResultDto twoHundredOneExport = service.runCustomReportForExport(TENANT_ID, queryWithSmallPreviewPage, ownerPrincipal);
        assertThat(twoHundredOneExport.getRows()).hasSize(201);

        // 10,000 row export (exact ceiling allowed)
        when(customReportRepository.executeAggregation(any(), any(), any(), any(), any(), any(), eq(10_001)))
                .thenReturn(buildAggregateRows(10_000));
        CustomReportResultDto maxCeilingExport = service.runCustomReportForExport(TENANT_ID, queryWithSmallPreviewPage, ownerPrincipal);
        assertThat(maxCeilingExport.getRows()).hasSize(10_000);
    }

    @Test
    @DisplayName("Export Path: Rejects > 10,000 rows with IllegalArgumentException before export generation")
    void testExportPath_OverCeiling_ThrowsIllegalArgumentException() {
        when(customReportRepository.executeAggregation(any(), any(), any(), any(), any(), any(), eq(10_001)))
                .thenReturn(buildAggregateRows(10_001));

        CustomReportQueryDto query = CustomReportQueryDto.builder()
                .dimensions(List.of("DATE"))
                .metrics(List.of("INVOICE_COUNT", "NET_BILLING"))
                .dateRange("LAST_30_DAYS")
                .build();

        assertThatThrownBy(() -> service.runCustomReportForExport(TENANT_ID, query, ownerPrincipal))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Export row limit exceeded")
                .hasMessageContaining("10000");
    }

    @Test
    @DisplayName("Non-Additive Counts: BRAND / PAYMENT_MODE summaryTotals uses exact distinct invoice count")
    void testNonAdditiveInvoiceCount_UsesDistinctCountOverride() {
        AggregateRow nike = new AggregateRow();
        nike.setDimension("Brand", "Nike");
        nike.setMetric(CustomReportMetric.INVOICE_COUNT, 1L);
        nike.setMetric(CustomReportMetric.UNITS_SOLD, 2L);

        AggregateRow puma = new AggregateRow();
        puma.setDimension("Brand", "Puma");
        puma.setMetric(CustomReportMetric.INVOICE_COUNT, 1L);
        puma.setMetric(CustomReportMetric.UNITS_SOLD, 1L);

        when(customReportRepository.executeAggregation(any(), any(), any(), any(), any(), any()))
                .thenReturn(new ArrayList<>(List.of(nike, puma)));
        when(customReportRepository.countDistinctInvoices(any(), any(), any(), any()))
                .thenReturn(1L);

        CustomReportQueryDto query = CustomReportQueryDto.builder()
                .dimensions(List.of("BRAND"))
                .metrics(List.of("INVOICE_COUNT", "UNITS_SOLD"))
                .dateRange("THIS_MONTH")
                .build();

        CustomReportResultDto result = service.runCustomReport(TENANT_ID, query, ownerPrincipal);
        // Must be 1 (true distinct invoice count), NOT 1 + 1 = 2
        assertThat(result.getSummaryTotals().get("Completed Invoice Count")).isEqualTo(1L);
        assertThat(result.getSummaryTotals().get("Units Sold")).isEqualTo(3L);
    }
}
