package com.footwear.saas.modules.inventory.dto;

import lombok.*;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockMovementDto {
    private Long id;
    private Long variantId;
    private String productName;
    private String articleNumber;
    private String brandName;
    private String sizeSystemCode;
    private String sizeValue;
    private String color;
    private String sku;
    private String barcode;
    private String movementType;
    private Integer quantity;
    private Integer balanceBefore;
    private Integer balanceAfter;
    private String reason;
    private String referenceNumber;
    private String performedBy;
    private Instant createdAt;
}

