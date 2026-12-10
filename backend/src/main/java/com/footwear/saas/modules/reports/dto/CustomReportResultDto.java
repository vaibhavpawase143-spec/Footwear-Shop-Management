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
public class CustomReportResultDto {
    private String name;
    private String chartType;

    @Builder.Default
    private List<String> dimensions = new ArrayList<>();

    @Builder.Default
    private List<String> metrics = new ArrayList<>();

    private String dateGrouping;
    private String startDate;
    private String endDate;

    @Builder.Default
    private List<String> headers = new ArrayList<>();

    @Builder.Default
    private List<Map<String, Object>> rows = new ArrayList<>();

    @Builder.Default
    private List<String> chartLabels = new ArrayList<>();

    @Builder.Default
    private List<Map<String, Object>> chartSeries = new ArrayList<>();

    @Builder.Default
    private Map<String, Object> summaryTotals = new HashMap<>();

    @Builder.Default
    private Map<String, String> metricDescriptions = new HashMap<>();

    private int totalRows;
    private int page;
    private int size;
    private int totalPages;

    private String generatedAt;
}
