package com.footwear.saas.modules.license.dto;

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
public class PublicPaymentInstructionsDto {

    private String upiId;
    private String accountHolderName;
    private String bankAccountNumber;
    private String ifscCode;
    private String bankName;
    private String paymentInstructions;

    private String currentLicenseStatus;
    private String currentPlanCode;
    private BigDecimal yearlyPrice;
    private String currency;
    private Instant licenseExpiresAt;

    private boolean canSubmitPayment;
    private String statusMessage;
}
