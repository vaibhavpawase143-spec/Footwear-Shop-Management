package com.footwear.saas.modules.inventory.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InventoryDto {
    private Long id;
    private Long variantId;
    private Long productId;
    private String productName;
    private String articleNumber;
    private String brandName;
    private String sizeSystemCode;
    private String sizeValue;
    private String color;
    private String sku;
    private String barcode;
    private BigDecimal sellingPrice;
    private BigDecimal mrp;
    private Integer quantity;
    private Integer lowStockThreshold;
    private String status; // 'IN_STOCK', 'LOW_STOCK', 'OUT_OF_STOCK'
    private Instant updatedAt;
}

