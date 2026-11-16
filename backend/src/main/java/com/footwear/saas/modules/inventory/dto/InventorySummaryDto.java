package com.footwear.saas.modules.inventory.dto;

import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InventorySummaryDto {
    private long totalTrackedVariants;
    private long totalStockUnits;
    private BigDecimal totalValuation;
    private long inStockCount;
    private long lowStockCount;
    private long outOfStockCount;
}

