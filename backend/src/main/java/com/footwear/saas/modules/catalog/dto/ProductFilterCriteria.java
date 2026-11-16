package com.footwear.saas.modules.catalog.dto;

import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProductFilterCriteria {
    private String keyword;
    private Long brandId;
    private Long categoryId;
    private String gender;
    private String status;
    private String color;
    private String sizeValue;
    private BigDecimal minPrice;
    private BigDecimal maxPrice;
}

