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
public class GstInvoiceDto {
    private Long invoiceId;
    private String tenantId;
    private Long saleId;
    private String invoiceNumber;
    private String invoiceType;
    private LocalDate invoiceDate;
    private String financialYear;

    private String supplierGstin;
    private String supplierLegalName;
    private String supplierTradeName;
    private String supplierAddress;
    private String supplierStateCode;
    private String supplierStateName;

    private String buyerGstin;
    private String buyerLegalName;
    private String buyerTradeName;
    private String buyerAddress;
    private String buyerStateCode;
    private String buyerStateName;
    private String buyerPhone;
    private String placeOfSupply;
    private Boolean isInterState;

    private BigDecimal totalTaxableAmount;
    private BigDecimal totalCgstAmount;
    private BigDecimal totalSgstAmount;
    private BigDecimal totalIgstAmount;
    private BigDecimal totalTaxAmount;
    private BigDecimal totalDiscountAmount;
    private BigDecimal roundingAdjustment;
    private BigDecimal grandTotal;

    private Boolean isReverseCharge;
    private Boolean isComposition;
    private String invoiceStatus;
    private String cancellationReason;
    private Instant cancelledAt;
    private String verificationQrData;
    private String upiPaymentQrData;
    private Instant createdAt;

    private List<GstInvoiceItemDto> items;
}
