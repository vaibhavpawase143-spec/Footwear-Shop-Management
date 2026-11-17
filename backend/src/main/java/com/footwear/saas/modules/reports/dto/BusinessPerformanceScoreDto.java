package com.footwear.saas.modules.reports.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BusinessPerformanceScoreDto {
    private Integer totalScore;
    private Integer salesScore;
    private Integer profitScore;
    private Integer inventoryScore;
    private Integer customerScore;
    private Integer expenseScore;
    private Integer previousScore;
    private BigDecimal scoreChange;
    private LocalDate scoreDate;
    private boolean alert5PercentDrop;
    private String metricsSnapshot;
}
