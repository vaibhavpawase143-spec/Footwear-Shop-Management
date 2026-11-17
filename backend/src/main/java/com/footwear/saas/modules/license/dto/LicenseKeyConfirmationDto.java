package com.footwear.saas.modules.license.dto;

import lombok.*;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LicenseKeyConfirmationDto {

    private String shopName;
    private String tenantId;
    private Long paymentRequestId;
    private BigDecimal verifiedPaymentAmount;
    private String planCode;
    private String planName;
    private int validityMonths;
    private int activationDeadlineDays;
}

