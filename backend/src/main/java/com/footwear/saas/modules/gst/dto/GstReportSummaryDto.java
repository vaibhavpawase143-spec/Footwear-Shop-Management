package com.footwear.saas.modules.gst.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GstReportSummaryDto {
    private String reportType;
    private String financialYear;
    private LocalDate startDate;
    private LocalDate endDate;
    private Long totalInvoices;
    private Long totalCreditNotes;
    private Long totalDebitNotes;
    private Long totalPurchases;

    private BigDecimal totalSalesTaxable;
    private BigDecimal totalSalesCgst;
    private BigDecimal totalSalesSgst;
    private BigDecimal totalSalesIgst;
    private BigDecimal totalSalesTax;
    private BigDecimal totalSalesGross;

    private BigDecimal totalCreditNotesTaxable;
    private BigDecimal totalCreditNotesTax;

    private BigDecimal totalPurchaseTaxable;
    private BigDecimal totalPurchaseCgst;
    private BigDecimal totalPurchaseSgst;
    private BigDecimal totalPurchaseIgst;
    private BigDecimal totalPurchaseTax;

    private BigDecimal totalEligibleItc;
    private BigDecimal totalIneligibleItc;

    private BigDecimal netOutputTaxLiability;
    private BigDecimal netTaxPayableAfterItc;
}
