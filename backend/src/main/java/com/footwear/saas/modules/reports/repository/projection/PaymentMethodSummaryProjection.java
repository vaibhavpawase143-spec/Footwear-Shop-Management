package com.footwear.saas.modules.reports.repository.projection;

import java.math.BigDecimal;

public interface PaymentMethodSummaryProjection {
    String getPaymentMethod();
    BigDecimal getTotalAmount();
    Long getPaymentCount();
}
