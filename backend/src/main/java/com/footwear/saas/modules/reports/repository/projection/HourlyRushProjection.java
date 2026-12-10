package com.footwear.saas.modules.reports.repository.projection;

import java.math.BigDecimal;

public interface HourlyRushProjection {
    Integer getHourOfDay();
    Long getInvoiceCount();
    BigDecimal getBillingAmount();
}
