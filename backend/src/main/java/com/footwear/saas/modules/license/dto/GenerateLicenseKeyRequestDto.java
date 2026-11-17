package com.footwear.saas.modules.license.dto;

import jakarta.validation.constraints.NotNull;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GenerateLicenseKeyRequestDto {

    @NotNull(message = "Payment request ID is required")
    private Long paymentRequestId;

    private String idempotencyKey;
}

