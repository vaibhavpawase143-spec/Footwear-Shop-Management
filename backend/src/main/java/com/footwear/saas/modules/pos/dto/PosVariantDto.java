package com.footwear.saas.modules.pos.dto;

import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PosVariantDto {
    private Long id;
    private Long productId;
    private String productName;
    private String articleNumber;
    private String brandName;
    private String categoryName;
    private String sizeSystemCode;
    private String sizeValue;
    private String color;
    private String sku;
    private String barcode;
    private BigDecimal sellingPrice;
    private BigDecimal mrp;
    private Integer availableStock;
    private String status;
}

