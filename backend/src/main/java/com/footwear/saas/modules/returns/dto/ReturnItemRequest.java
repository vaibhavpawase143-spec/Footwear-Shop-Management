package com.footwear.saas.modules.returns.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReturnItemRequest {

    @NotNull(message = "Sale item ID is required")
    private Long saleItemId;

    @NotNull(message = "Quantity is required")
    @Min(value = 1, message = "Quantity must be at least 1")
    private Integer quantity;

    @NotBlank(message = "Item condition (RESALABLE, DAMAGED, DEFECTIVE) is required")
    private String itemCondition;

    private String conditionNotes;
}

