package com.footwear.saas.modules.inventory.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OpeningStockRequest {

    @NotNull(message = "Product variant ID is required")
    private Long variantId;

    @NotNull(message = "Opening quantity is required")
    @Min(value = 0, message = "Quantity cannot be negative")
    private Integer quantity;

    private Integer lowStockThreshold;

    private String notes;

    private Long locationId;
}

