package com.footwear.saas.modules.inventory.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockAdjustmentRequest {

    @NotBlank(message = "Adjustment type is required (e.g. PHYSICAL_COUNT, DAMAGED, MISSING, CORRECTION)")
    private String adjustmentType;

    @NotBlank(message = "Adjustment reason is required")
    @Size(max = 255, message = "Reason cannot exceed 255 characters")
    private String reason;

    private String notes;

    @NotEmpty(message = "At least one adjustment item is required")
    @Valid
    private List<StockAdjustmentItemRequest> items;

    private Long locationId;
}

