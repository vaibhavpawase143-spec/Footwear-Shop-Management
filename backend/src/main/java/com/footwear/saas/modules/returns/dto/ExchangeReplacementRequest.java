package com.footwear.saas.modules.returns.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExchangeReplacementRequest {

    @NotNull(message = "Replacement variant ID is required")
    private Long variantId;

    @NotNull(message = "Replacement quantity is required")
    @Min(value = 1, message = "Quantity must be at least 1")
    private Integer quantity;
}

