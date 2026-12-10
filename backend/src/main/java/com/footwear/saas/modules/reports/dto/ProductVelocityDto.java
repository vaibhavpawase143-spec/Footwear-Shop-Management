package com.footwear.saas.modules.reports.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductVelocityDto {
    private Long variantId;
    private Long productId;
    private String sku;
    private String productName;
    private String articleNumber;
    private String brandName;
    private String sizeValue;
    private String color;

    private Long grossUnitsSold;
    private Long unitsReturned;
    private Long unitsExchangedIn; // Replacement taken
    private Long netUnitsMoved;    // Gross - Returned + Exchanged

    private Integer currentStockQuantity;
    private String velocityClassification; // FAST_MOVING, MODERATE, SLOW_MOVING, DEAD_STOCK
}
