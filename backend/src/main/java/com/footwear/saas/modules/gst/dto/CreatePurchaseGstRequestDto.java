package com.footwear.saas.modules.gst.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreatePurchaseGstRequestDto {
    @NotBlank(message = "Supplier GSTIN is required")
    private String supplierGstin;

    @NotBlank(message = "Supplier name is required")
    private String supplierName;

    private String supplierAddress;
    private String supplierStateCode;

    @NotBlank(message = "Supplier invoice number is required")
    private String supplierInvoiceNumber;

    @NotNull(message = "Invoice date is required")
    private LocalDate invoiceDate;

    private String placeOfSupply;
    private Boolean isInterState;
    private Boolean isReverseCharge;
    private String invoiceAttachmentUrl;
    private Boolean ocrExtracted;

    private List<PurchaseItemRequest> items;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PurchaseItemRequest {
        private String itemDescription;
        private String hsnCode;
        private Integer quantity;
        private BigDecimal unitPrice;
        private BigDecimal taxableAmount;
        private BigDecimal gstRate;
        private BigDecimal cgstAmount;
        private BigDecimal sgstAmount;
        private BigDecimal igstAmount;
    }
}
