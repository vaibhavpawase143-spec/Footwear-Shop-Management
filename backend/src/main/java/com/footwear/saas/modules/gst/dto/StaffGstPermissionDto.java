package com.footwear.saas.modules.gst.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StaffGstPermissionDto {
    private Long permissionId;
    private String tenantId;
    private Long staffId;
    private Boolean canCreateInvoices;
    private Boolean canManagePurchases;
    private Boolean canViewReports;
}
