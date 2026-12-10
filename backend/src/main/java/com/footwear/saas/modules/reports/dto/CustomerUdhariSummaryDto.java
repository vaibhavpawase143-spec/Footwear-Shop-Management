package com.footwear.saas.modules.reports.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerUdhariSummaryDto {
    private String tenantId;
    private Long totalCustomersWithDebt;
    private BigDecimal totalOutstandingBalance;
    private BigDecimal totalCreditLimitAssigned;
    private BigDecimal creditUtilizationPercentage;

    // Portfolio aging totals
    private BigDecimal agingCurrent0To30Days;
    private BigDecimal aging31To60Days;
    private BigDecimal aging61To90Days;
    private BigDecimal agingOver90Days;

    @Builder.Default
    private BigDecimal agingUnallocatedBalance = BigDecimal.ZERO;

    @Builder.Default
    private BigDecimal totalCustomerAdvance = BigDecimal.ZERO;

    @Builder.Default
    private BigDecimal totalReconciliationDiscrepancy = BigDecimal.ZERO;

    @Builder.Default
    private BigDecimal netPortfolioBalance = BigDecimal.ZERO;

    @Builder.Default
    private List<CustomerAgingDto> topDebtors = new ArrayList<>();
}
