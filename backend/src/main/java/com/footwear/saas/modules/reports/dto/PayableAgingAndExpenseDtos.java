package com.footwear.saas.modules.reports.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

public class PayableAgingAndExpenseDtos {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SupplierPayableAgingItemDto {
        private Long supplierId;
        private String supplierCode;
        private String supplierName;
        private BigDecimal totalPayable;
        private BigDecimal bucket0To30;
        private BigDecimal bucket31To60;
        private BigDecimal bucket61To90;
        private BigDecimal bucket90Plus;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SupplierPayableAgingDto {
        private String tenantId;
        private BigDecimal totalPayable;
        private BigDecimal total0To30;
        private BigDecimal total31To60;
        private BigDecimal total61To90;
        private BigDecimal total90Plus;
        private List<SupplierPayableAgingItemDto> suppliers;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ExpenseCategoryItemDto {
        private String category;
        private Long entryCount;
        private BigDecimal totalAmount;
        private BigDecimal sharePercent;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ExpenseCategoryBreakdownDto {
        private String tenantId;
        private Long locationId;
        private BigDecimal totalExpenses;
        private List<ExpenseCategoryItemDto> categories;
    }
}
