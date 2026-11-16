package com.footwear.saas.modules.inventory.dto;

import lombok.*;

import java.time.Instant;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockAdjustmentDto {
    private Long id;
    private String adjustmentNumber;
    private String adjustmentType;
    private String reason;
    private String notes;
    private String status;
    private String performedBy;
    private List<StockAdjustmentItemDto> items;
    private Instant createdAt;
    private Instant updatedAt;
}

