package com.footwear.saas.modules.license.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RegenerateLicenseKeyRequestDto {

    @NotBlank(message = "Mandatory reason is required for license key regeneration")
    private String reason;

    private String idempotencyKey;
}

