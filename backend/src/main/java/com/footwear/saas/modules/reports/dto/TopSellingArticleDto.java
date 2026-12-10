package com.footwear.saas.modules.reports.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TopSellingArticleDto {
    private Long productId;
    private String articleNumber;
    private String productName;
    private Long brandId;
    private String brandName;
    private Long categoryId;
    private String categoryName;
    private Long unitsSold;
    private BigDecimal grossSalesAmount;
    private BigDecimal discountAmount;
    private BigDecimal netItemSalesAmount;
    private Long invoiceCount;
    private Long returnedUnits;
}
