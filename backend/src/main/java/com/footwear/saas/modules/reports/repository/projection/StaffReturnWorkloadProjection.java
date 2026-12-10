package com.footwear.saas.modules.reports.repository.projection;

import java.math.BigDecimal;

public interface StaffReturnWorkloadProjection {
    Long getProcessedById();
    String getProcessedByName();
    Long getProcessedCount();
    BigDecimal getNetRefundAmount();
    BigDecimal getAdditionalPaymentAmount();
}
