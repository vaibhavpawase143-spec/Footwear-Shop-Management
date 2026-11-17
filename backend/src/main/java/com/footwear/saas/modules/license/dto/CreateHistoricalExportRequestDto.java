package com.footwear.saas.modules.license.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.*;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateHistoricalExportRequestDto {

    @NotBlank(message = "Export category is required")
    private String exportCategory; // ALL, SALES, INVENTORY, PRODUCTS, CUSTOMERS, SUPPLIERS, RETURNS, INVOICES

    @NotBlank(message = "File format is required")
    @Pattern(regexp = "^(CSV|XLSX|PDF)$", message = "Format must be CSV, XLSX, or PDF")
    private String fileFormat;

    private LocalDate startDate;
    private LocalDate endDate;
}

