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
public class DigitalReceiptDto {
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

    // Sale Info
    private Long saleId;
    private String saleNumber;
    private String publicAccessToken;
    private Instant createdAt;
    private String salespersonName;
    private String customerName;
    private String customerPhone;

    // Items
    private List<ReceiptItemDto> items;

    // Financials
    private BigDecimal subtotal;
    private BigDecimal discountAmount;
    private BigDecimal taxAmount;
    private BigDecimal grandTotal;
    private BigDecimal paidAmount;
    private BigDecimal changeAmount;
    private BigDecimal dueAmount;

    // Payments
    private List<SalePaymentDto> payments;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ReceiptItemDto {
        private String productName;
        private String articleNumber;
        private String brandName;
        private String sizeValue;
        private String color;
        private String sku;
        private Integer quantity;
        private BigDecimal unitPrice;
        private BigDecimal mrp;
        private BigDecimal discountAmount;
        private BigDecimal totalPrice;
    }
}

