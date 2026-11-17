package com.footwear.saas.modules.backup.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BackupPricingPlanDto {
    private Long id;
    private String planCode;
    private String planName;
    private BigDecimal priceInr;
    private String billingCycle;
    private Long storageLimitBytes;
    private Integer freeRestoresCount;
    private BigDecimal extraRestorePriceInr;
    private Integer retentionDays;
    private Boolean isActive;
}
