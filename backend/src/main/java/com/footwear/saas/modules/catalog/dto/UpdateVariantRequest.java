package com.footwear.saas.modules.catalog.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateVariantRequest {

    private Long sizeSystemId;

    private Long sizeId;

    @Size(max = 20, message = "Size value must not exceed 20 characters")
    private String sizeValue;

    @Size(max = 50, message = "Color must not exceed 50 characters")
    private String color;

    @Size(max = 100, message = "SKU must not exceed 100 characters")
    private String sku;

    @Size(max = 100, message = "Barcode must not exceed 100 characters")
    private String barcode;

    @DecimalMin(value = "0.0", inclusive = true, message = "Selling price must not be negative")
    private BigDecimal sellingPrice;

    @DecimalMin(value = "0.0", inclusive = true, message = "MRP must not be negative")
    private BigDecimal mrp;

    private String status;
}

