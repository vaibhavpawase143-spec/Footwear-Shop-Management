package com.footwear.saas.modules.license.dto;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VerifyPaymentRequestDto {

    @Size(max = 500, message = "Verification notes cannot exceed 500 characters")
    private String notes;
}
