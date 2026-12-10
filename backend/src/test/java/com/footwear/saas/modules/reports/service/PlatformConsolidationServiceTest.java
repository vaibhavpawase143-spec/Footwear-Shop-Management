package com.footwear.saas.modules.reports.service;

import com.footwear.saas.modules.reports.dto.PlatformConsolidationDto;
import com.footwear.saas.modules.reports.dto.TenantConsolidationRowDto;
import com.footwear.saas.modules.reports.repository.PlatformConsolidationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlatformConsolidationServiceTest {

    @Mock
    private PlatformConsolidationRepository consolidationRepository;

    private PlatformConsolidationService service;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(Instant.parse("2026-12-06T06:00:00Z"), ZoneOffset.UTC);
        service = new PlatformConsolidationService(consolidationRepository, fixedClock);
    }

    @Test
    @DisplayName("Consolidation: Computes grand totals, sorts, paginates, and includes V28 UNSUPPORTED_DATA_GAP markers")
    void testGeneratePlatformConsolidation_TotalsSortingAndGaps() {
        TenantConsolidationRowDto r1 = TenantConsolidationRowDto.builder()
                .tenantId("t-1").tenantName("Alpha Shoes").subdomain("alpha").currency("INR")
                .invoiceCount(10).unitsSold(15).grossBilling(new BigDecimal("10000.00"))
                .discounts(new BigDecimal("500.00")).netBilling(new BigDecimal("9500.00"))
                .collections(new BigDecimal("9000.00")).returnsRefund(new BigDecimal("200.00"))
                .outstandingUdhari(new BigDecimal("500.00")).stockUnits(40).stockRetailValuation(new BigDecimal("40000.00"))
                .build();
        TenantConsolidationRowDto r2 = TenantConsolidationRowDto.builder()
                .tenantId("t-2").tenantName("Beta Footwear").subdomain("beta").currency("INR")
                .invoiceCount(20).unitsSold(30).grossBilling(new BigDecimal("20000.00"))
                .discounts(new BigDecimal("1000.00")).netBilling(new BigDecimal("19000.00"))
                .collections(new BigDecimal("18000.00")).returnsRefund(BigDecimal.ZERO)
                .outstandingUdhari(new BigDecimal("1000.00")).stockUnits(60).stockRetailValuation(new BigDecimal("60000.00"))
                .build();

        when(consolidationRepository.countAllActiveTenants()).thenReturn(2);
        when(consolidationRepository.aggregateAcrossActiveTenants(eq(List.of()), any(), any()))
                .thenReturn(new java.util.ArrayList<>(List.of(r1, r2)));

        PlatformConsolidationDto dto = service.generatePlatformConsolidation(
                null, null, null, "netBilling", "DESC", 0, 1
        );

        assertThat(dto.getTotalActiveTenants()).isEqualTo(2);
        assertThat(dto.getMatchedTenants()).isEqualTo(2);
        assertThat(dto.getTotalInvoices()).isEqualTo(30L);
        assertThat(dto.getTotalUnitsSold()).isEqualTo(45L);
        assertThat(dto.getTotalNetBilling()).isEqualByComparingTo("28500.00");
        assertThat(dto.getTotalOutstandingUdhari()).isEqualByComparingTo("1500.00");
        assertThat(dto.getTotalStockUnits()).isEqualTo(100L);
        assertThat(dto.getTenants()).hasSize(1);
        assertThat(dto.getTenants().get(0).getTenantId()).isEqualTo("t-2"); // Higher netBilling first
        assertThat(dto.getTotalPages()).isEqualTo(2);
        assertThat(dto.getUnsupportedDataGaps()).containsExactly(
                "INTRA_TENANT_BRANCHES_NOT_MODELED_IN_V28",
                "WAREHOUSE_TRANSFERS_NOT_MODELED_IN_V28"
        );
    }

    @Test
    @DisplayName("Consolidation: Rejects reversed startDate > endDate with IllegalArgumentException")
    void testResolveBoundaries_ReversedDates_Throws() {
        Instant s = Instant.parse("2026-12-05T00:00:00Z");
        Instant e = Instant.parse("2026-12-01T00:00:00Z");
        assertThatThrownBy(() -> service.resolveBoundaries(s, e))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("startDate cannot be after endDate");
    }
}
