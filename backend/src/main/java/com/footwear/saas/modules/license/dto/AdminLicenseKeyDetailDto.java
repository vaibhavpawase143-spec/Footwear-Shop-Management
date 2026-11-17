package com.footwear.saas.modules.license.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminLicenseKeyDetailDto {

    private Long id;
    private String tenantId;
    private String shopName;
    private String maskedKey;
    private String status;
    private String generatedBy;
    private Instant generatedAt;
    private Instant expiresAt;
    private Instant activatedAt;
    private BigDecimal paymentAmount;
    private String paymentStatus;
    private Long paymentRequestId;
}

