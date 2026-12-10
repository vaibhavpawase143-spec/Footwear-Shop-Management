package com.footwear.saas.modules.reports.repository.projection;

import java.math.BigDecimal;

public interface ArticleReturnProjection {
    Long getProductId();
    Long getUnitsReturned();
    BigDecimal getRefundAmount();
}
