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
public class ProcessExchangeRequest {

    @NotNull(message = "Sale ID is required")
    private Long saleId;

    @NotEmpty(message = "At least one item must be returned for exchange")
    @Valid
    private List<ReturnItemRequest> returnItems;

    @NotEmpty(message = "At least one replacement item is required for exchange")
    @Valid
    private List<ExchangeReplacementRequest> replacementItems;

    private String additionalPaymentMethod; // CASH or UPI (if customer pays difference)

    private String additionalPaymentReference;

    private String refundPaymentMethod; // CASH or UPI (if customer gets difference back)

    private String refundPaymentReference;

    @NotBlank(message = "Exchange reason is required")
    private String reason;

    private String notes;

    private String idempotencyKey;

    private Long processedLocationId;
}

