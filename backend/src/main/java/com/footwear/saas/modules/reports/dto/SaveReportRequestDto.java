package com.footwear.saas.modules.reports.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SaveReportRequestDto {

    @NotBlank(message = "Report name is required")
    private String name;

    private String description;

    @NotBlank(message = "Category is required")
    private String category;

    @NotBlank(message = "Query configuration is required")
    private String queryConfig;

    @Builder.Default
    private String chartType = "TABLE";

    private Boolean isOwnerTemplate;

    private Boolean isGlobalTemplate;
}
