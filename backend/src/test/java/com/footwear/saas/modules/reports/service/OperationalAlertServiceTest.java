package com.footwear.saas.modules.reports.service;

import com.footwear.saas.modules.reports.dto.CustomerUdhariSummaryDto;
import com.footwear.saas.modules.reports.dto.OperationalAlertDto;
import com.footwear.saas.modules.reports.dto.ProductVelocityDto;
import com.footwear.saas.modules.reports.dto.SalesOverviewDto;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OperationalAlertServiceTest {

    @Mock
    private ReportsAnalyticsService analyticsService;

    private final Clock fixedClock = Clock.fixed(Instant.parse("2026-12-06T06:30:00Z"), ZoneOffset.UTC);

    @Test
    void generateAlerts_emitsAllFourAlertsWhenThresholdsBreached() {
        OperationalAlertService service = new OperationalAlertService(analyticsService, fixedClock);

        SalesOverviewDto todayOverview = SalesOverviewDto.builder()
                .netBillingValue(new BigDecimal("200.00"))
                .grossBillingAmount(new BigDecimal("200.00"))
                .totalRefunds(BigDecimal.ZERO)
                .build();
        SalesOverviewDto trailingOverview = SalesOverviewDto.builder()
                .netBillingValue(new BigDecimal("7000.00")) // avg 1000/day -> 50% = 500
                .grossBillingAmount(new BigDecimal("7000.00"))
                .totalRefunds(BigDecimal.ZERO)
                .build();
        SalesOverviewDto thirtyDayOverview = SalesOverviewDto.builder()
                .netBillingValue(new BigDecimal("10000.00"))
                .grossBillingAmount(new BigDecimal("10000.00"))
                .totalRefunds(new BigDecimal("2500.00")) // 25% -> CRITICAL
                .build();

        when(analyticsService.generateSalesOverview(eq("t1"), any(), any()))
                .thenReturn(todayOverview, trailingOverview, thirtyDayOverview);

        when(analyticsService.generateProductVelocity(eq("t1"), any(), any()))
                .thenReturn(List.of(
                        ProductVelocityDto.builder().sku("SKU-1").currentStockQuantity(0).netUnitsMoved(10L).build(),
                        ProductVelocityDto.builder().sku("SKU-2").currentStockQuantity(2).netUnitsMoved(30L).build()
                ));

        when(analyticsService.generateCustomerUdhariSummary("t1"))
                .thenReturn(CustomerUdhariSummaryDto.builder()
                        .totalOutstandingBalance(new BigDecimal("1000.00"))
                        .aging31To60Days(new BigDecimal("300.00"))
                        .agingOver90Days(new BigDecimal("200.00"))
                        .build());

        List<OperationalAlertDto> alerts = service.generateAlerts("t1");
        assertThat(alerts).extracting(OperationalAlertDto::getId)
                .containsExactly("REVENUE_DROP", "RETURN_RATE_SPIKE", "CRITICAL_LOW_STOCK", "UDHARI_OVERDUE_CONCENTRATION");
        assertThat(alerts.get(0).getSeverity()).isEqualTo("WARNING");
        assertThat(alerts.get(1).getSeverity()).isEqualTo("CRITICAL");
        assertThat(alerts.get(2).getSeverity()).isEqualTo("CRITICAL");
        assertThat(alerts.get(3).getSeverity()).isEqualTo("CRITICAL");
    }

    @Test
    void generateAlerts_emitsNominalInfoAlertWhenHealthy() {
        OperationalAlertService service = new OperationalAlertService(analyticsService, fixedClock);

        SalesOverviewDto healthy = SalesOverviewDto.builder()
                .netBillingValue(new BigDecimal("1500.00"))
                .grossBillingAmount(new BigDecimal("1500.00"))
                .totalRefunds(new BigDecimal("50.00"))
                .build();

        when(analyticsService.generateSalesOverview(eq("t1"), any(), any())).thenReturn(healthy);
        when(analyticsService.generateProductVelocity(eq("t1"), any(), any())).thenReturn(List.of());
        when(analyticsService.generateCustomerUdhariSummary("t1"))
                .thenReturn(CustomerUdhariSummaryDto.builder()
                        .totalOutstandingBalance(BigDecimal.ZERO)
                        .build());

        List<OperationalAlertDto> alerts = service.generateAlerts("t1");
        assertThat(alerts).hasSize(1);
        assertThat(alerts.get(0).getId()).isEqualTo("ALL_METRICS_NOMINAL");
        assertThat(alerts.get(0).getSeverity()).isEqualTo("INFO");
    }
}
