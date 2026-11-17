package com.footwear.saas.modules.gst.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Gstr2bReconciliationDto {
    private String financialYear;
    private String month;
    private BigDecimal totalPurchasesRecorded;
    private BigDecimal totalItcAvailableInBooks;
    private BigDecimal totalMatchedAmount;
    private BigDecimal totalUnmatchedInBooks;
    private BigDecimal totalUnmatchedInPortal;
    private List<ReconciliationItem> items;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ReconciliationItem {
        private String supplierGstin;
        private String invoiceNumber;
        private BigDecimal booksTaxable;
        private BigDecimal booksTax;
        private String matchStatus; // MATCHED, MISMATCH, MISSING_IN_GSTR2B, MISSING_IN_BOOKS
    }
}
