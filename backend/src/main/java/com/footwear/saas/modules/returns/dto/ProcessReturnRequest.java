package com.footwear.saas.modules.returns.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProcessReturnRequest {

    @NotNull(message = "Sale ID is required")
    private Long saleId;

    @NotEmpty(message = "At least one item must be returned")
    @Valid
    private List<ReturnItemRequest> items;

    @NotBlank(message = "Refund payment method (CASH or UPI) is required")
    private String refundPaymentMethod;

    private String refundPaymentReference;

    @NotBlank(message = "Return reason is required")
    private String reason;

    private String notes;

    private String idempotencyKey;

    private Long processedLocationId;
}

