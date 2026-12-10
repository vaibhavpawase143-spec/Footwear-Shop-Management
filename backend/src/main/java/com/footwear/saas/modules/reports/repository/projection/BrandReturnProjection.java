package com.footwear.saas.modules.reports.repository.projection;

import java.math.BigDecimal;

public interface BrandReturnProjection {
    Long getBrandId();
    String getBrandName();
    Long getUnitsReturned();
    BigDecimal getRefundAmount();
}
