package com.footwear.saas.modules.license.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateIncidentRequestDto {

    @NotBlank(message = "Severity is required")
    @Pattern(regexp = "^(P1|P2|P3|P4)$", message = "Severity must be P1, P2, P3, or P4")
    private String severity;

    @NotBlank(message = "Title is required")
    private String title;

    @NotBlank(message = "Description is required")
    private String description;

    private String affectedTenants;
}

