package com.footwear.saas.modules.reports.repository.projection;

import java.math.BigDecimal;

public interface ArticleContributionProjection {
    Long getProductId();
    String getArticleNumber();
    String getProductName();
    Long getBrandId();
    String getBrandName();
    Long getCategoryId();
    String getCategoryName();
    Long getUnitsSold();
    BigDecimal getGrossSalesAmount();
    BigDecimal getDiscountAmount();
    BigDecimal getNetItemSalesAmount();
    Long getInvoiceCount();
}
