package com.footwear.saas.modules.gst.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GstRateDto {
    private Long rateId;
    private String tenantId;
    private BigDecimal ratePercentage;
    private String displayName;
    private Boolean isStandard;
    private Boolean isDefault;
    private Boolean isActive;
}
