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
public class PurchaseGstEntryDto {
    private Long purchaseEntryId;
    private String tenantId;
    private String supplierGstin;
    private String supplierName;
    private String supplierAddress;
    private String supplierStateCode;
    private String supplierInvoiceNumber;
    private LocalDate invoiceDate;
    private String financialYear;
    private String placeOfSupply;
    private Boolean isInterState;
    private Boolean isReverseCharge;

    private BigDecimal totalTaxableAmount;
    private BigDecimal totalCgstAmount;
    private BigDecimal totalSgstAmount;
    private BigDecimal totalIgstAmount;
    private BigDecimal totalTaxAmount;
    private BigDecimal grandTotal;

    private String itcEligibility;
    private String ineligibilityReason;
    private String invoiceAttachmentUrl;
    private Boolean ocrExtracted;
    private Boolean verifiedByOwner;
    private Instant verifiedAt;
    private Instant createdAt;

    private List<PurchaseGstItemDto> items;
}
