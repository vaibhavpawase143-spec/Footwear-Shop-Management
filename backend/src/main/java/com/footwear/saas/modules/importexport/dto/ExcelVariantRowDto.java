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
public class ExcelVariantRowDto {
    private int rowNum;
    private String articleNumber;
    private String sizeSystemName; // UK, US, EU, IND
    private String sizeValue;
    private String color;
    private String sku;
    private String barcode;
    private BigDecimal sellingPrice;
    private BigDecimal mrp;
    private BigDecimal costPrice;
    private Integer openingStock; // strictly for new variants only
}
