package com.footwear.saas.modules.importexport.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ImportValidationResultDto {
    private boolean valid;
    private int totalProducts;
    private int totalVariants;
    private int newProducts;
    private int existingProducts;
    private int newVariants;
    private int existingVariants;

    @Builder.Default
    private List<ValidationErrorDto> errors = new ArrayList<>();

    @Builder.Default
    private List<String> warnings = new ArrayList<>();

    @Builder.Default
    private List<ExcelProductRowDto> products = new ArrayList<>();

    @Builder.Default
    private List<ExcelVariantRowDto> variants = new ArrayList<>();

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ValidationErrorDto {
        private String sheet;
        private int rowNum;
        private String field;
        private String message;
    }
}
