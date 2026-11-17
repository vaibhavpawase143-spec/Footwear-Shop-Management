package com.footwear.saas.modules.importexport.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ImportSummaryDto {
    private Long id;
    private String importNumber;
    private String fileName;
    private String importedBy;
    private String status;
    private int totalProducts;
    private int totalVariants;
    private int newProducts;
    private int newVariants;
    private int updatedProducts;
    private int skippedRecords;
    private int failedRecords;
    private String errorDetailsJson;
    private Instant createdAt;
}
