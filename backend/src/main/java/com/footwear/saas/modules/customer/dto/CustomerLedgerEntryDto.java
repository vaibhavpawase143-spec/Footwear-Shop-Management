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
public class CustomerLedgerEntryDto {
    private Long id;
    private Long customerId;
    private String customerName;
    private Long saleId;
    private String saleNumber;
    private String entryType;
    private BigDecimal amount;
    private BigDecimal balanceBefore;
    private BigDecimal balanceAfter;
    private String paymentMethod;
    private String referenceNumber;
    private String notes;
    private String createdBy;
    private Instant createdAt;
}

