package com.footwear.saas.modules.reports.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OperationalAlertDto {
    private String id;
    private String category;
    private String severity; // CRITICAL, WARNING, INFO
    private String titleEn;
    private String titleMr;
    private String messageEn;
    private String messageMr;
    private String metricValue;
    private String thresholdValue;
    private String generatedAt;
}
