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
public class HourlyRushItemDto {
    private Integer hourOfDay; // 0 - 23
    private String timeSlotLabel; // e.g. "17:00 - 18:00"
    private Long invoiceCount;
    private BigDecimal billingAmount;
    private Long unitsSold;
}
