package com.footwear.saas.modules.reports.repository.projection;

import java.math.BigDecimal;

public interface SalesTrendProjection {
    String getPeriodBucket();
    Long getInvoiceCount();
    BigDecimal getGrossBilling();
    BigDecimal getPaidAmount();
    BigDecimal getDueAmount();
}
