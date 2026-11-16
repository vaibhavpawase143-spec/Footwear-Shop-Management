package com.footwear.saas.modules.returns.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EligibleItemDto {
    private Long saleItemId;
    private Long variantId;
    private String productName;
    private String articleNumber;
    private String brandName;
    private String sizeSystem;
    private String sizeValue;
    private String color;
    private String sku;
    private Integer purchasedQuantity;
    private Integer alreadyReturnedQuantity;
    private Integer remainingReturnableQuantity;
    private BigDecimal netUnitPrice;
    private BigDecimal mrp;
}

