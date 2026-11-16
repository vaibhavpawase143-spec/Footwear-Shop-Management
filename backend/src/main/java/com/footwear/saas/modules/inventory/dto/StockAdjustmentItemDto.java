package com.footwear.saas.modules.inventory.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockAdjustmentItemDto {
    private Long id;
    private Long variantId;
    private String productName;
    private String articleNumber;
    private String sizeValue;
    private String color;
    private String sku;
    private Integer systemQuantity;
    private Integer physicalQuantity;
    private Integer differenceQuantity;
    private String notes;
}

