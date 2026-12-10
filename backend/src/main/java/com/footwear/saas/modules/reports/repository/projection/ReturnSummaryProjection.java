package com.footwear.saas.modules.reports.repository.projection;

import java.math.BigDecimal;

public interface ReturnSummaryProjection {
    Long getReturnCount();
    BigDecimal getTotalReturnAmount();
    BigDecimal getNetRefundAmount();
    BigDecimal getAdditionalPaymentAmount();
}
