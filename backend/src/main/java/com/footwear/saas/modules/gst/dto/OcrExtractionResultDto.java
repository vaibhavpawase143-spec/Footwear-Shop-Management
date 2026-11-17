package com.footwear.saas.modules.gst.dto;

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
public class OcrExtractionResultDto {
    private String supplierGstin;
    private String supplierName;
    private String supplierInvoiceNumber;
    private LocalDate invoiceDate;
    private BigDecimal taxableAmount;
    private BigDecimal cgstAmount;
    private BigDecimal sgstAmount;
    private BigDecimal igstAmount;
    private BigDecimal totalAmount;
    private Double confidenceScore;
    private List<ExtractedItem> extractedItems;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ExtractedItem {
        private String description;
        private String hsnCode;
        private Integer quantity;
        private BigDecimal unitPrice;
        private BigDecimal taxableAmount;
        private BigDecimal gstRate;
        private BigDecimal totalAmount;
    }
}
