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
public class SalesTrendItemDto {
    private String periodBucket; // e.g. "2026-11-23" or "2026-W47" or "2026-11"
    private Long invoiceCount;
    private BigDecimal grossBilling;
    private BigDecimal taxableAmount;
    private BigDecimal taxAmount;
    private BigDecimal paidAmount;
    private BigDecimal dueAmount;
}
