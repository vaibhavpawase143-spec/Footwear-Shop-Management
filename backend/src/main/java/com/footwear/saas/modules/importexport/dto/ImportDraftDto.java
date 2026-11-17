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
public class ImportDraftDto {
    private Long id;
    private String draftName;
    private String fileName;
    private Long fileSizeBytes;
    private String status;
    private String currentEditorUsername;
    private Instant lockAcquiredAt;
    private Instant expiresAt;
    private Instant recoveryUntil;
    private String createdBy;
    private Instant createdAt;
    private int totalProducts;
    private int totalVariants;
    private boolean locked;
    private String dataJson;
}
