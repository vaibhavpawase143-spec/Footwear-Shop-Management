package com.footwear.saas.modules.reports.repository.projection;

import java.math.BigDecimal;

public interface BrandContributionProjection {
    Long getBrandId();
    String getBrandName();
    Long getUnitsSold();
    BigDecimal getGrossSalesAmount();
    BigDecimal getDiscountAmount();
    BigDecimal getNetItemSalesAmount();
    Long getInvoiceCount();
}
