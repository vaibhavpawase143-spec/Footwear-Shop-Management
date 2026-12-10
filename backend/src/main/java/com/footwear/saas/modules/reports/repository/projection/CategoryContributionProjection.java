package com.footwear.saas.modules.reports.repository.projection;

import java.math.BigDecimal;

public interface CategoryContributionProjection {
    Long getCategoryId();
    String getCategoryName();
    Long getUnitsSold();
    BigDecimal getGrossSalesAmount();
    BigDecimal getDiscountAmount();
    BigDecimal getNetItemSalesAmount();
    Long getInvoiceCount();
}
