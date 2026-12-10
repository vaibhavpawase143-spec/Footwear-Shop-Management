package com.footwear.saas.modules.reports.repository.projection;

import java.math.BigDecimal;

public interface SalespersonSalesProjection {
    Long getStaffId();
    String getStaffName();
    Long getInvoiceCount();
    BigDecimal getGrossBilling();
    BigDecimal getTaxableSales();
    BigDecimal getPaidAmount();
    BigDecimal getDueAmount();
}
