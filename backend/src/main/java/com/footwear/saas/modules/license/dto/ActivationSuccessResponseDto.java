package com.footwear.saas.modules.license.dto;

import lombok.*;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ActivationSuccessResponseDto {

    private Long licenseId;
    private String tenantId;
    private String licensePlan;
    private Instant activationDate;
    private Instant expiryDate;
    private String licenseStatus;
    private String maskedLicenseKey;
}

