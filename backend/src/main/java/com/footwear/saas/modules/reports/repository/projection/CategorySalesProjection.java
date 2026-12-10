package com.footwear.saas.modules.reports.repository.projection;

import java.math.BigDecimal;

public interface CategorySalesProjection {
    String getCategoryName();
    Long getUnitsSold();
    BigDecimal getGrossSalesAmount();
    Long getInvoiceCount();
}
