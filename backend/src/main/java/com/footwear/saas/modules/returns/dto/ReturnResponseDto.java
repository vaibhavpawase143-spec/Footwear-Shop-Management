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
public class ReturnResponseDto {
    private Long id;
    private String returnNumber;
    private String returnType;
    private Long saleId;
    private String originalSaleNumber;
    private String processedByName;
    private String customerName;
    private String customerPhone;
    private BigDecimal totalReturnAmount;
    private BigDecimal replacementTotalAmount;
    private BigDecimal netRefundAmount;
    private BigDecimal additionalPaymentAmount;
    private String refundPaymentMethod;
    private String refundPaymentReference;
    private String additionalPaymentMethod;
    private String additionalPaymentReference;
    private String reason;
    private String notes;
    private List<ReturnItemDto> returnItems;
    private List<ExchangeItemDto> exchangeItems;
    private Instant createdAt;
}

