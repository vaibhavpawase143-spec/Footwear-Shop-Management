package com.footwear.saas.modules.pos.dto;

import com.footwear.saas.modules.billing.dto.BillCustomizationDto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PublicInvoiceDto {
    // Store Info
    private String storeName;
    private String storeAddress;
    private String storePhone;
    private String storeEmail;
    private String taxNumber;
    private String currency;
    private String receiptHeaderMessage;
    private String receiptFooterMessage;

    // Bill Customization & Snapshot
    private BillCustomizationDto customization;

    // Public Sale Metadata
    private String saleNumber;
    private String publicAccessToken;
    private Instant createdAt;
    private String customerName;
    private String customerPhone;

    // Item Snapshots
    private List<PublicInvoiceItemDto> items;

    // Financial Totals
    private BigDecimal subtotal;
    private BigDecimal discountAmount;
    private BigDecimal taxAmount;
    private BigDecimal grandTotal;
    private BigDecimal paidAmount;
    private BigDecimal changeAmount;
    private BigDecimal dueAmount;

    // Payments
    private List<PublicPaymentDto> payments;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PublicInvoiceItemDto {
        private String productName;
        private String articleNumber;
        private String brandName;
        private String sizeSystem;
        private String sizeValue;
        private String color;
        private String sku;
        private Integer quantity;
        private BigDecimal unitPrice;
        private BigDecimal mrp;
        private BigDecimal discountAmount;
        private BigDecimal itemTotal;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PublicPaymentDto {
        private String paymentMethod;
        private BigDecimal amount;
        private String upiReference;
        private Instant createdAt;
    }
}
