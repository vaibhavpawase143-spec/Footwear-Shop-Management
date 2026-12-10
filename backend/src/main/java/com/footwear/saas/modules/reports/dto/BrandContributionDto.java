package com.footwear.saas.modules.reports.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BrandContributionDto {
    private Long brandId;
    private String brandName;
    private BigDecimal grossSalesAmount;
    private BigDecimal discountAmount;
    private BigDecimal netItemSalesAmount;
    private Long unitsSold;
    private Long invoiceCount;
    private BigDecimal revenueSharePercentage;
    private BigDecimal unitSharePercentage;
    private Long returnedUnits;
    private BigDecimal returnedRefundAmount;
    @Builder.Default
    private Long replacementUnits = 0L;
    @Builder.Default
    private BigDecimal replacementValue = BigDecimal.ZERO;
    private List<TopSellingArticleDto> topArticles;
}
