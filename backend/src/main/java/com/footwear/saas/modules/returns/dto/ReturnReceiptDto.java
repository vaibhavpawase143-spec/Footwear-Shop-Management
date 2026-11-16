package com.footwear.saas.modules.returns.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReturnReceiptDto {
    private String storeName;
    private String storeAddress;
    private String storePhone;
    private String storeEmail;
    private String taxNumber;
    private String currency;
    private String returnNumber;
    private String returnType;
    private String originalSaleNumber;
    private Instant createdAt;
    private String processedByName;
    private String customerName;
    private String customerPhone;
    private String reason;
    private BigDecimal totalReturnAmount;
    private BigDecimal replacementTotalAmount;
    private BigDecimal netRefundAmount;
    private BigDecimal additionalPaymentAmount;
    private String refundPaymentMethod;
    private String refundPaymentReference;
    private String additionalPaymentMethod;
    private String additionalPaymentReference;
    private List<ReturnItemDto> returnedItems;
    private List<ExchangeItemDto> exchangeItems;
    private String receiptFooterMessage;
}

