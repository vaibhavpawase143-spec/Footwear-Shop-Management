package com.footwear.saas.modules.pos.dto;

import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SaleItemDto {
    private Long id;
    private Long variantId;
    private String productName;
    private String articleNumber;
    private String brandName;
    private String sizeSystem;
    private String sizeValue;
    private String color;
    private String sku;
    private String barcode;
    private BigDecimal unitPrice;
    private BigDecimal mrp;
    private Integer quantity;
    private BigDecimal discountAmount;
    private BigDecimal itemTotal;
}

