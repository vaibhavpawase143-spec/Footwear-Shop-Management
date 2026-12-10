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
public class GstAnalyticsDto {
    private String tenantId;
    private Instant periodStart;
    private Instant periodEnd;
    private boolean isGstRegistered;
    private String registrationType; // REGULAR, COMPOSITION, UNREGISTERED
    private String gstin;

    private Long b2bInvoiceCount;
    private BigDecimal b2bTaxableValue;
    private BigDecimal b2bTaxAmount;

    private Long b2cInvoiceCount;
    private BigDecimal b2cTaxableValue;
    private BigDecimal b2cTaxAmount;

    private BigDecimal totalTaxableValue;
    private BigDecimal totalCgst;
    private BigDecimal totalSgst;
    private BigDecimal totalIgst;
    private BigDecimal totalOutputTax;

    private BigDecimal totalCreditNoteTaxable;
    private BigDecimal totalCreditNoteTax;

    private BigDecimal netOutputTaxLiability;

    private BigDecimal eligibleItc;
    private String itcNotice;
}
