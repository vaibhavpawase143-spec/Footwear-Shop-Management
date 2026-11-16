package com.footwear.saas.modules.pos.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SalePaymentDto {
    private Long id;
    private String paymentMethod;
    private BigDecimal amount;
    private String upiReference;
    private String status;
    private Instant createdAt;
}

