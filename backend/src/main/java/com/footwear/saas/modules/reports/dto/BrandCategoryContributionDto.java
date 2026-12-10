package com.footwear.saas.modules.reports.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BrandCategoryContributionDto {
    private Instant startDate;
    private Instant endDate;
    private BigDecimal totalGrossSales;
    private BigDecimal totalDiscountAmount;
    private BigDecimal totalNetSales;
    private Long totalUnitsSold;
    private Long totalInvoices;
    private List<BrandContributionDto> brands;
    private List<CategoryContributionDto> categories;
    private List<TopSellingArticleDto> topArticles;
    @Builder.Default
    private String metricSemantics = "ITEM_LEVEL_NET_SALES_AND_PERIOD_COUNTER_RETURNS";
    @Builder.Default
    private String revenueShareStatus = "AVAILABLE";
    @Builder.Default
    private String unitShareStatus = "AVAILABLE";
}
