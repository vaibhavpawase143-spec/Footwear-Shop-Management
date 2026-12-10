package com.footwear.saas.modules.reports.repository.projection;

import java.math.BigDecimal;

public interface BrandSalesProjection {
    String getBrandName();
    Long getUnitsSold();
    BigDecimal getGrossSalesAmount();
    Long getInvoiceCount();
}
