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
public class GstProductSettingDto {
    private Long productSettingId;
    private String tenantId;
    private Long productId;
    private String productName;
    private String hsnCodeOverride;
    private Long gstRateIdOverride;
    private BigDecimal ratePercentageOverride;
    private String calculationModeOverride;
    private Boolean isEnabled;
}
