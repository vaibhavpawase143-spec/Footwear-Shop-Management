package com.footwear.saas.modules.license.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResolveIncidentRequestDto {

    @NotBlank(message = "Root cause analysis is mandatory")
    private String rootCauseAnalysis;

    @NotBlank(message = "Solution description is mandatory")
    private String solution;

    @NotBlank(message = "Technical changes detail is mandatory")
    private String technicalChanges;

    @NotBlank(message = "Testing evidence is mandatory")
    private String testingEvidence;

    private String rollbackDetails;
}

