package com.footwear.saas.modules.license.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UnlockActivationRequestDto {

    @NotBlank(message = "Unlock reason is mandatory")
    private String reason;
}

