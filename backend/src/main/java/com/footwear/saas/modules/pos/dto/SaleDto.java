package com.footwear.saas.modules.pos.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SaleDto {
    private Long id;
    private String saleNumber;
    private String publicAccessToken;
    private Long salespersonId;
    private String salespersonName;
    private String customerName;
    private String customerPhone;
    private Long customerId;
    private BigDecimal subtotal;
    private BigDecimal taxRate;
    private BigDecimal taxAmount;
    private BigDecimal discountPercentage;
    private BigDecimal discountAmount;
    private BigDecimal grandTotal;
    private BigDecimal paidAmount;
    private BigDecimal changeAmount;
    private BigDecimal dueAmount;
    private java.time.LocalDate dueDate;
    private String paymentStatus;
    private String notes;
    private List<SaleItemDto> items;
    private List<SalePaymentDto> payments;
    private Instant createdAt;
}

