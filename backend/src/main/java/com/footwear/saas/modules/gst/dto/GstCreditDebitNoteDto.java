package com.footwear.saas.modules.gst.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GstCreditDebitNoteDto {
    private Long noteId;
    private String tenantId;
    private String noteType;
    private String noteNumber;
    private LocalDate issueDate;
    private String financialYear;
    private Long originalInvoiceId;
    private String originalInvoiceNumber;
    private LocalDate originalInvoiceDate;
    private Long returnId;
    private String reason;

    private String buyerGstin;
    private String buyerLegalName;
    private String buyerTradeName;
    private String buyerStateCode;
    private String placeOfSupply;
    private Boolean isInterState;

    private BigDecimal totalTaxableAmount;
    private BigDecimal totalCgstAmount;
    private BigDecimal totalSgstAmount;
    private BigDecimal totalIgstAmount;
    private BigDecimal totalTaxAmount;
    private BigDecimal grandTotal;
    private String noteStatus;
    private Instant createdAt;

    private List<GstCreditDebitNoteItemDto> items;
}
