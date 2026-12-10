package com.footwear.saas.modules.reports.repository.projection;

import java.math.BigDecimal;

public interface CategoryExchangeProjection {
    Long getCategoryId();
    String getCategoryName();
    Long getReplacementUnits();
    BigDecimal getReplacementValue();
}
