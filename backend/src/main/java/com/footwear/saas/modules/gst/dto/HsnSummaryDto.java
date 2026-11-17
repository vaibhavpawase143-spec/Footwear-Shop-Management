package com.footwear.saas.modules.gst.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HsnSummaryDto {
    private String hsnCode;
    private String description;
    private String uqc;
    private Long totalQuantity;
    private BigDecimal totalValue;
    private BigDecimal taxableValue;
    private BigDecimal rate;
    private BigDecimal cgstAmount;
    private BigDecimal sgstAmount;
    private BigDecimal igstAmount;
    private BigDecimal totalTax;
}
