package com.footwear.saas.modules.tenant.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TenantSettingsDto {
    private String tenantId;
    private Boolean allowStaffDiscount;
    private BigDecimal maxDiscountPercentage;
    private Integer lowStockAlertThreshold;
    private Boolean enableLoyaltyPoints;
    private BigDecimal defaultTaxRate;
    private String receiptHeaderMessage;
    private String receiptFooterMessage;
    private Instant updatedAt;
}

