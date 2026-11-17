package com.footwear.saas.modules.license.dto;

import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreatePaymentRequestDto {

    @NotNull(message = "Payment amount is required")
    @DecimalMin(value = "0.01", message = "Payment amount must be greater than zero")
    private BigDecimal amount;

    @NotBlank(message = "Transaction reference (UTR / UPI Ref) is required")
    @Size(min = 4, max = 100, message = "Transaction reference must be between 4 and 100 characters")
    @Pattern(regexp = "^\\s*[a-zA-Z0-9_-]+\\s*$", message = "Transaction reference must contain only letters, digits, underscores, or hyphens")
    private String transactionReference;

    @NotNull(message = "Payment date is required")
    @PastOrPresent(message = "Payment date cannot be in the future")
    private LocalDate paymentDate;

    @NotBlank(message = "Payment application is required")
    @Pattern(regexp = "^(GOOGLE_PAY|PHONEPE|PAYTM|BANK_TRANSFER|OTHER)$", 
             message = "Payment application must be GOOGLE_PAY, PHONEPE, PAYTM, BANK_TRANSFER, or OTHER")
    private String paymentApp;

    @Builder.Default
    @Pattern(regexp = "^(UPI|BANK_TRANSFER)$", message = "Payment method must be UPI or BANK_TRANSFER")
    private String paymentMethod = "UPI";

    @Size(max = 500, message = "Remarks cannot exceed 500 characters")
    private String remarks;
}

