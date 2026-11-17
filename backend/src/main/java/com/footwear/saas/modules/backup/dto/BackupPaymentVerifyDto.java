package com.footwear.saas.modules.backup.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BackupPaymentVerifyDto {

    @NotNull(message = "Payment request ID is required")
    private Long paymentRequestId;

    @NotBlank(message = "Status is required (APPROVED or REJECTED)")
    private String status; // APPROVED, REJECTED

    private String verifiedTransactionReference;

    private String rejectionReason;
}
