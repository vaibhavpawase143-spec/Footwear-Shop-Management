package com.footwear.saas.modules.license.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ActivateLicenseKeyRequestDto {

    @NotBlank(message = "License key is required")
    private String licenseKey;

    @AssertTrue(message = "Activation confirmation is required")
    private Boolean confirmation;
}

