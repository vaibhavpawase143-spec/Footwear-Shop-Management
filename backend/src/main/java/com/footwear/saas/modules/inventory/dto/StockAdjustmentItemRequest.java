package com.footwear.saas.modules.inventory.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockAdjustmentItemRequest {

    @NotNull(message = "Variant ID is required")
    private Long variantId;

    @NotNull(message = "Physical counted quantity is required")
    @Min(value = 0, message = "Physical quantity cannot be negative")
    private Integer physicalQuantity;

    @Size(max = 255, message = "Notes cannot exceed 255 characters")
    private String notes;
}

