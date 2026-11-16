package com.footwear.saas.modules.catalog.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProductVariantDto {
    private Long id;
    private Long productId;
    private String productName;
    private String articleNumber;
    private String brandName;
    private Long sizeSystemId;
    private String sizeSystemCode;
    private Long sizeId;
    private String sizeValue;
    private String color;
    private String sku;
    private String barcode;
    private BigDecimal sellingPrice;
    private BigDecimal mrp;
    private String status;
    private Instant createdAt;
    private Instant updatedAt;
}

