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
public class PlatformConsolidationDto {
    private Instant startDate;
    private Instant endDate;

    private int totalActiveTenants;
    private int matchedTenants;

    private long totalInvoices;
    private long totalUnitsSold;
    private BigDecimal totalGrossBilling;
    private BigDecimal totalDiscounts;
    private BigDecimal totalNetBilling;
    private BigDecimal totalCollections;
    private BigDecimal totalReturnsRefund;
    private BigDecimal totalOutstandingUdhari;
    private long totalStockUnits;
    private BigDecimal totalStockRetailValuation;

    private List<TenantConsolidationRowDto> tenants;

    private int page;
    private int size;
    private long totalElements;
    private int totalPages;

    private List<String> unsupportedDataGaps;
    private String generatedAt;
}
