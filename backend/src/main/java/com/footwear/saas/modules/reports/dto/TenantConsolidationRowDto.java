package com.footwear.saas.modules.reports.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TenantConsolidationRowDto {
    private String tenantId;
    private String tenantName;
    private String subdomain;
    private String city;
    private String state;
    private String currency;

    private long invoiceCount;
    private long unitsSold;
    private BigDecimal grossBilling;
    private BigDecimal discounts;
    private BigDecimal netBilling;
    private BigDecimal collections;
    private BigDecimal returnsRefund;
    private BigDecimal outstandingUdhari;
    private long stockUnits;
    private BigDecimal stockRetailValuation;
}
