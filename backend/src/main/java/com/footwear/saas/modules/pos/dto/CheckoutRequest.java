package com.footwear.saas.modules.pos.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import lombok.*;

import java.math.BigDecimal;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CheckoutRequest {

    private String idempotencyKey;

    @NotEmpty(message = "Cart cannot be empty")
    @Valid
    private List<CartItemRequest> items;

    private String customerName;

    private String customerPhone;

    @DecimalMin(value = "0.00", message = "Discount percentage cannot be negative")
    private BigDecimal discountPercentage;

    @DecimalMin(value = "0.00", message = "Discount amount cannot be negative")
    private BigDecimal discountAmount;

    @Valid
    private List<PaymentRequest> payments;

    private Boolean allowCredit;

    private java.time.LocalDate dueDate;

    private String notes;

    private Long locationId;
}

