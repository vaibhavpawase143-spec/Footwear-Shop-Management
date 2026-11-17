package com.footwear.saas.modules.gst.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateCustomRateDto {
    @NotNull(message = "Rate percentage is required")
    @DecimalMin(value = "0.00", message = "Rate percentage must be at least 0.00")
    @DecimalMax(value = "100.00", message = "Rate percentage cannot exceed 100.00")
    private BigDecimal ratePercentage;

    @NotBlank(message = "Display name is required (e.g. 18% GST)")
    private String displayName;
}
