package com.footwear.saas.modules.reports.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ComparativeSalesOverviewDto {
    private String tenantId;
    private String comparisonMode; // PREVIOUS_PERIOD, PREVIOUS_MONTH, SAME_PERIOD_LAST_YEAR

    private Instant currentPeriodStart;
    private Instant currentPeriodEnd;
    private Instant comparisonPeriodStart;
    private Instant comparisonPeriodEnd;

    private ComparativeMetricDto grossBilling;
    private ComparativeMetricDto invoiceCount;
    private ComparativeMetricDto averageOrderValue;
    private ComparativeMetricDto actualCollections;
    private ComparativeMetricDto netBillingValue;

    private List<SalesTrendItemDto> currentTrend;
    private List<SalesTrendItemDto> comparisonTrend;

    @Builder.Default
    private String netBillingSemantics = "TRANSACTION_PERIOD_NET_BILLING_ACTIVITY";
}
