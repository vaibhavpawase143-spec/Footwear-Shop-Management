package com.footwear.saas.modules.importexport.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ImportCommitRequestDto {

    @NotNull(message = "Draft ID is required")
    private Long draftId;

    /**
     * Global decision for duplicate records: SKIP, UPDATE, or NEW_SKU
     */
    @Builder.Default
    private String duplicateDecision = "SKIP";

    /**
     * Optional SKU-level overrides: Map of SKU -> action ("SKIP", "UPDATE", "NEW_SKU")
     */
    private Map<String, String> itemDecisions;
}
