package com.footwear.saas.modules.license.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DirectIssueLicenseKeyRequestDto {

    @NotBlank(message = "Shop / Tenant ID is required")
    private String tenantId;

    @Min(value = 1, message = "Validity must be at least 1 month")
    @Max(value = 60, message = "Validity cannot exceed 60 months")
    private Integer validityMonths;

    private String referenceNote;

    private String idempotencyKey;
}
