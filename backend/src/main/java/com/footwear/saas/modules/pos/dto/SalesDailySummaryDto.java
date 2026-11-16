package com.footwear.saas.modules.pos.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SalesDailySummaryDto {
    private long totalSalesCount;
    private BigDecimal totalRevenue;
    private BigDecimal cashRevenue;
    private BigDecimal upiRevenue;
    private BigDecimal totalDiscountGiven;
}

