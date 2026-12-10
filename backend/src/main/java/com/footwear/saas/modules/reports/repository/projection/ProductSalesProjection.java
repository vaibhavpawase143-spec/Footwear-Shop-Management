package com.footwear.saas.modules.reports.repository.projection;

import java.math.BigDecimal;

public interface ProductSalesProjection {
    Long getProductId();
    String getArticleNumber();
    String getProductName();
    String getBrandName();
    String getCategoryName();
    Long getUnitsSold();
    BigDecimal getGrossSalesAmount();
    Long getInvoiceCount();
}
