package com.footwear.saas.modules.reports.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SalespersonPerformanceDto {
    private Long staffId;
    private String staffName;
    private String attributionType; // ASSIGNED, UNASSIGNED

    // 1. Sales Performance Metrics
    private Long completedInvoices;
    private BigDecimal grossBilling;
    private Long unitsSold;
    private BigDecimal averageOrderValue;

    // 2. Sales-Origin Return Metrics (attributable to the original sale's salesperson)
    private Long originReturnCount;
    private Long originReturnedUnits;
    private BigDecimal originRefundAmount;
    private BigDecimal returnRateUnits; // (originReturnedUnits / unitsSold) * 100
    private String returnRateStatus; // AVAILABLE, NO_SALES, UNSUPPORTED_DATA_GAP

    // 3. Operational Return-Processing Workload (transactions processed by this staff at counter)
    private Long processedReturnCount;
    private BigDecimal processedRefundAmount;
    private BigDecimal processedExchangeAdditions;
}
