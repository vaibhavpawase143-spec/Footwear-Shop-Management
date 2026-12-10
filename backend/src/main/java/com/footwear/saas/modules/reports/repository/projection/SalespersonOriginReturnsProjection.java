package com.footwear.saas.modules.reports.repository.projection;

import java.math.BigDecimal;

public interface SalespersonOriginReturnsProjection {
    Long getStaffId();
    Long getReturnCount();
    BigDecimal getNetRefundAmount();
    BigDecimal getTotalReturnAmount();
}
