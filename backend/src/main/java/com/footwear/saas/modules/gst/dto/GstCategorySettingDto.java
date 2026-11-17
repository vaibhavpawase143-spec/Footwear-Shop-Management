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
public class GstCategorySettingDto {
    private Long categorySettingId;
    private String tenantId;
    private Long categoryId;
    private String categoryName;
    private String hsnCode;
    private Long gstRateId;
    private BigDecimal ratePercentage;
    private Boolean isEnabled;
}
