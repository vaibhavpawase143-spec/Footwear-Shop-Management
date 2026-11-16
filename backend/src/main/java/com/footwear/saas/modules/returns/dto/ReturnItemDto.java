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
public class ReturnItemDto {
    private Long id;
    private Long saleItemId;
    private Long returnedVariantId;
    private String productName;
    private String articleNumber;
    private String brandName;
    private String sizeSystem;
    private String sizeValue;
    private String color;
    private String sku;
    private Integer quantity;
    private BigDecimal unitPrice;
    private BigDecimal totalRefundAmount;
    private String itemCondition;
    private Boolean restocked;
    private String conditionNotes;
}

