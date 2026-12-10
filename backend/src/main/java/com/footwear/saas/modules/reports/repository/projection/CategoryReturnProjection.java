package com.footwear.saas.modules.reports.repository.projection;

import java.math.BigDecimal;

public interface CategoryReturnProjection {
    Long getCategoryId();
    String getCategoryName();
    Long getUnitsReturned();
    BigDecimal getRefundAmount();
}
