package com.footwear.saas.modules.maintenance.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HardResetRequestDto {

    @NotBlank(message = "Confirmation phrase is required")
    private String confirmationPhrase; // Must be "DELETE MY SHOP DATA"

    @NotBlank(message = "Password is required for security verification")
    private String password;
}
