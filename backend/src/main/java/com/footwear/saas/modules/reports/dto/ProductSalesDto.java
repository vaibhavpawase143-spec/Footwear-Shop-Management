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
public class ProductSalesDto {
    private Long productId;
    private String articleNumber;
    private String productName;
    private String brandName;
    private String categoryName;
    private Long unitsSold;
    private BigDecimal grossSalesAmount;
    private Long invoiceCount;
}
