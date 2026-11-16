package com.footwear.saas.modules.catalog.dto;

import lombok.*;

import java.time.Instant;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProductDto {
    private Long id;
    private String name;
    private String articleNumber;
    private Long brandId;
    private String brandName;
    private Long categoryId;
    private String categoryName;
    private Long subcategoryId;
    private String subcategoryName;
    private String description;
    private String gender;
    private String images;
    private String status;
    private int variantCount;
    private List<ProductVariantDto> variants;
    private Instant createdAt;
    private Instant updatedAt;
}

