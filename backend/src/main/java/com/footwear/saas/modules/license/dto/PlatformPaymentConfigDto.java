package com.footwear.saas.modules.license.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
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
public class PlatformPaymentConfigDto {

    private Long id;

    @NotBlank(message = "UPI ID is required")
    @Size(max = 100, message = "UPI ID cannot exceed 100 characters")
    private String upiId;

    @NotBlank(message = "Account holder name is required")
    @Size(max = 100, message = "Account holder name cannot exceed 100 characters")
    private String accountHolderName;

    @Size(max = 50, message = "Bank account number cannot exceed 50 characters")
    private String bankAccountNumber;

    @Size(max = 20, message = "IFSC code cannot exceed 20 characters")
    private String ifscCode;

    @Size(max = 100, message = "Bank name cannot exceed 100 characters")
    private String bankName;

    private String paymentInstructions;

    private Boolean isActive;

    /**
     * Optional convenience field allowing Super Admin to inspect and update the annual plan price.
     */
    private BigDecimal yearlyPlanPrice;

    private Instant updatedAt;
}

