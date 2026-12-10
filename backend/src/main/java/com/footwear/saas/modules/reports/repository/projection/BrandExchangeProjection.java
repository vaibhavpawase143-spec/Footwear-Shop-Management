package com.footwear.saas.modules.reports.repository.projection;

import java.math.BigDecimal;

public interface BrandExchangeProjection {
    Long getBrandId();
    String getBrandName();
    Long getReplacementUnits();
    BigDecimal getReplacementValue();
}
