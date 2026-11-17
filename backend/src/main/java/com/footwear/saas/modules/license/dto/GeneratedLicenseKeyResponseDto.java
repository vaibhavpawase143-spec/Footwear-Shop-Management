package com.footwear.saas.modules.license.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GeneratedLicenseKeyResponseDto {

    private Long id;
    private String tenantId;
    private String shopName;
    private String planCode;
    private BigDecimal amount;
    private String rawKey; // Plaintext returned once to Super Admin
    private String keyMask;
    private String status;
    private Instant expiresAt;
    private int validityMonths;
    private Instant generatedAt;
}

