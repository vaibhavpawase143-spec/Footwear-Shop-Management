package com.footwear.saas.modules.customer.dto;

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
public class CustomerPaymentReceiptDto {
    private String receiptNumber;
    private Long customerId;
    private String customerName;
    private String customerPhone;
    private BigDecimal amount;
    private String paymentMethod;
    private String transactionReference;
    private BigDecimal previousBalance;
    private BigDecimal remainingBalance;
    private String notes;
    private String receivedBy;
    private Instant createdAt;
}

