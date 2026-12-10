package com.footwear.saas.modules.reports.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomReportQueryDto {

    private String name;

    private String category; // SALES, INVENTORY, PRODUCTS, RETURNS, CUSTOMERS

    @Builder.Default
    private List<String> dimensions = new ArrayList<>(); // e.g. "DATE", "BRAND", "CATEGORY", "SALESPERSON", "PAYMENT_MODE"

    @Builder.Default
    private List<String> metrics = new ArrayList<>(); // e.g. "INVOICE_COUNT", "GROSS_BILLING", "NET_BILLING", "UNITS_SOLD", etc.

    @Builder.Default
    private String dateRange = "LAST_30_DAYS"; // TODAY, YESTERDAY, LAST_7_DAYS, LAST_30_DAYS, THIS_MONTH, PREVIOUS_MONTH, CUSTOM

    private LocalDate startDate;

    private LocalDate endDate;

    @Builder.Default
    private String dateGrouping = "DAY"; // DAY, MONTH, YEAR

    @Builder.Default
    private Map<String, Object> filters = new HashMap<>();

    @Builder.Default
    private String chartType = "BAR"; // TABLE, BAR, LINE, PIE, AREA

    @Builder.Default
    private Integer page = 0;

    @Builder.Default
    private Integer size = 50;

    private String sortBy;

    @Builder.Default
    private String sortDirection = "ASC"; // ASC, DESC
}
