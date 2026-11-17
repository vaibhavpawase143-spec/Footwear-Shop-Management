package com.footwear.saas.modules.reports.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StaffReportPermissionDto {
    private Long userId;
    private String username;
    private String fullName;
    private boolean canViewSales;
    private boolean canViewProfit;
    private boolean canViewExpenses;
    private boolean canViewPurchases;
    private boolean canViewCollections;
    private boolean canExport;
    private boolean canCreateCustom;
}
