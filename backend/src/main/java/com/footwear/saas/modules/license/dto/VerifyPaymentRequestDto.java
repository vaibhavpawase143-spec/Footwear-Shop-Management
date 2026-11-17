package com.footwear.saas.modules.license.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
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
public class VerifyPaymentRequestDto {

    @NotNull(message = "Actual verified amount is required")
    @DecimalMin(value = "0.01", message = "Verified amount must be greater than zero")
    private BigDecimal actualAmount;

    @NotBlank(message = "Actual transaction reference / UTR is required")
    @Size(min = 6, max = 100, message = "Actual transaction reference must be between 6 and 100 characters")
    private String actualTransactionReference;

    @NotNull(message = "Actual payment date is required")
    @PastOrPresent(message = "Actual payment date cannot be in the future")
    private LocalDate actualPaymentDate;

    @Size(max = 500, message = "Verification notes cannot exceed 500 characters")
    private String notes;

    public VerifyPaymentRequestDto(String notes) {
        this.notes = notes;
    }
}
