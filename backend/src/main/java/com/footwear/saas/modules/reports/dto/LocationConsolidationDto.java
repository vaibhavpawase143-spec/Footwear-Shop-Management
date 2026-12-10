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
public class LocationConsolidationDto {
    private String tenantId;
    private Instant startDate;
    private Instant endDate;

    private long totalLocationStockUnits;
    private long totalInTransitUnits;
    private long totalConservedTenantStockUnits;
    private BigDecimal totalStockRetailValuation;

    private long totalInvoices;
    private long totalUnitsSold;
    private BigDecimal totalGrossBilling;
    private BigDecimal totalNetBilling;
    private BigDecimal totalCollections;
    private BigDecimal totalReturnsRefund;

    private List<LocationConsolidationRowDto> locations;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LocationConsolidationRowDto {
        private Long locationId;
        private String code;
        private String name;
        private String locationType;
        private boolean isDefault;

        private long invoiceCount;
        private long unitsSold;
        private BigDecimal grossBilling;
        private BigDecimal netBilling;
        private BigDecimal collections;
        private BigDecimal returnsRefund;

        private long stockUnits;
        private BigDecimal stockRetailValuation;
        private long inTransitOutUnits;
        private long inTransitInUnits;
    }
}
