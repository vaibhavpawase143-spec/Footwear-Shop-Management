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
public class InventorySummaryDto {
    private String tenantId;
    private Long totalVariantsCount;
    private Long totalPhysicalUnits;
    private Long lowStockVariantsCount;
    private Long outOfStockVariantsCount;

    // Strict Valuation Naming
    private BigDecimal retailValuationSellingPriceBasis; // sum(qty * selling_price)
    private BigDecimal mrpValuation;                     // sum(qty * mrp)

    @Builder.Default
    private String costValuationStatus = "UNSUPPORTED_DATA_GAP";
    @Builder.Default
    private String costValuationMessage = "Unit cost_price is not tracked in the database schema. Historical or cost valuation is unsupported.";

    private BigDecimal costValuationBasis;
}
