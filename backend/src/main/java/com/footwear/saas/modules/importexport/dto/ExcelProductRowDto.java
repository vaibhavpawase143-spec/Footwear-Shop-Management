package com.footwear.saas.modules.importexport.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExcelProductRowDto {
    private int rowNum;
    private String articleNumber;
    private String name;
    private String brandName;
    private String categoryName;
    private String subcategoryName;
    private String gender; // MEN, WOMEN, KIDS, UNISEX
    private String description;
    private String imageUrl;
}
