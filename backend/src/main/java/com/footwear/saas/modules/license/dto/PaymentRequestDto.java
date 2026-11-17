package com.footwear.saas.modules.license.dto;

import com.footwear.saas.modules.license.entity.PaymentRequestStatus;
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
public class PaymentRequestDto {

    private Long id;
    private String tenantId;
    private String shopName;
    private Long tenantLicenseId;
    private Long requestedPlanId;
    private String planCode;
    private String planName;

    private BigDecimal amount;
    private BigDecimal planPriceSnapshot;
    private String currency;
    private String paymentMethod;
    private String paymentApp;
    private String transactionReference;
    private LocalDate paymentDate;
    private PaymentRequestStatus paymentRequestStatus;
    private String remarks;

    private boolean hasScreenshot;
    private String screenshotContentType;

    private Instant submittedAt;
    private String reviewedBy;
    private Instant reviewedAt;
    private String rejectionReason;
    private BigDecimal verifiedAmount;
    private String verifiedTransactionReference;
    private String verificationNotes;

    private Instant createdAt;
    private Instant updatedAt;
}

