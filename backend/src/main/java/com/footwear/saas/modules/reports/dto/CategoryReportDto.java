package com.footwear.saas.modules.reports.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CategoryReportDto {
    private String category;
    private String period;
    private String generatedAt;

    @Builder.Default
    private Map<String, Object> summaryMetrics = new HashMap<>();

    @Builder.Default
    private List<String> chartLabels = new ArrayList<>();

    @Builder.Default
    private List<Map<String, Object>> chartSeries = new ArrayList<>();

    @Builder.Default
    private List<String> tableHeaders = new ArrayList<>();

    @Builder.Default
    private List<Map<String, Object>> tableRows = new ArrayList<>();
}
