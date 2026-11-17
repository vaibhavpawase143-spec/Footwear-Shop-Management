package com.footwear.saas.modules.license.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SuspendLicenseRequestDto {

    @NotBlank(message = "Reason is mandatory")
    private String reason;
}

