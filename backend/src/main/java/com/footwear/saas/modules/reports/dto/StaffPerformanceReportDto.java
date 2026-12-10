package com.footwear.saas.modules.reports.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StaffPerformanceReportDto {
    private String tenantId;
    private Instant periodStart;
    private Instant periodEnd;
    private String scope; // TENANT_WIDE or STAFF_SELF

    // Aggregate summary
    private BigDecimal totalAttributedSales;
    private Long totalCompletedInvoices;
    private Long totalUnitsSold;
    private Integer activeSalespersonCount;

    // Leaderboard highlight
    private String topPerformerName;
    private BigDecimal topPerformerBilling;

    // Detailed staff breakdown
    private List<SalespersonPerformanceDto> salespersons;

    // Disclosures & operational semantics
    @Builder.Default
    private String salesOriginReturnSemantics = "SALES_COHORT_RETURN_RATE";

    @Builder.Default
    private String returnProcessingSemantics = "OPERATIONAL_WORKLOAD_PROCESSED_BY";
}
