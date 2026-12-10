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
public class ComparativeMetricDto {
    private BigDecimal currentValue;
    private BigDecimal comparisonValue;
    private BigDecimal absoluteDelta;
    private BigDecimal percentageChange;
    /**
     * Comparison growth calculation status:
     * - AVAILABLE: Standard growth percentage calculated from positive baseline
     * - NEW_ACTIVITY: Comparison period had 0 baseline while current has positive activity (percentage change is undefined, not +100%)
     * - NO_CHANGE: Both comparison and current values are 0 (percentage change is 0.00%)
     * - NOT_APPLICABLE: Baseline was negative or invalid for growth calculation
     */
    private String status;
}
