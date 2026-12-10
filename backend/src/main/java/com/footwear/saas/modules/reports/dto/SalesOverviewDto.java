package com.footwear.saas.modules.reports.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SalesOverviewDto {
    private String tenantId;
    private Instant periodStart;
    private Instant periodEnd;

    private Long totalInvoices;
    private BigDecimal grossBillingAmount;     // Total invoice value including tax
    private BigDecimal taxableSalesValue;       // Sales value before output tax
    private BigDecimal discountTotal;           // Discounts given
    private BigDecimal outputTaxTotal;          // Tax collected
    private BigDecimal totalRefunds;            // Refunds disbursed from returns
    private BigDecimal additionalExchangesReceived; // Additional money received on exchanges
    private BigDecimal netBillingValue;         // Gross billing - refunds + exchange additions (Transaction-period net billing activity)
    private BigDecimal actualCollections;       // Immediate checkout payments received
    private BigDecimal outstandingDueAmount;    // Credit balance remaining on invoices
    private BigDecimal averageInvoiceValue;     // AOV

    @Builder.Default
    private String netBillingSemantics = "TRANSACTION_PERIOD_NET_BILLING_ACTIVITY";

    @Builder.Default
    private String cogsStatus = "UNSUPPORTED_DATA_GAP";
    @Builder.Default
    private String cogsMessage = "Purchase cost is not tracked in the current database schema.";

    @Builder.Default
    private String profitStatus = "UNSUPPORTED_DATA_GAP";
    @Builder.Default
    private String profitMessage = "Cost of Goods Sold and Store Expenses are not tracked; profit cannot be calculated.";

    private BigDecimal totalCogs;
    private BigDecimal grossProfit;
    private BigDecimal totalExpenses;
    private BigDecimal netProfit;
}
