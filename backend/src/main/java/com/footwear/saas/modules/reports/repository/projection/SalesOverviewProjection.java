package com.footwear.saas.modules.reports.repository.projection;

import java.math.BigDecimal;

public interface SalesOverviewProjection {
    Long getTotalInvoices();
    BigDecimal getGrossBillingAmount();
    BigDecimal getTaxableSalesValue();
    BigDecimal getDiscountTotal();
    BigDecimal getOutputTaxTotal();
    BigDecimal getPaidAmountTotal();
    BigDecimal getDueAmountTotal();
}
