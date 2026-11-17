package com.footwear.saas.modules.gst.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ShopGstSettingDto {
    private Long settingId;
    private String tenantId;
    private String gstRegistrationType;
    private String gstin;
    private String legalBusinessName;
    private String tradeName;
    private String registeredAddress;
    private String stateCode;
    private String stateName;
    private Boolean isCompositionScheme;
    private BigDecimal compositionRate;
    private String defaultCalculationMode;
    private String certificateUrl;
    private Boolean isEnabled;
    private LocalDate effectiveFrom;
    private Instant createdAt;
    private Instant updatedAt;
}
