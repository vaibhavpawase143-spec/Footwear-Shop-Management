package com.footwear.saas.modules.backup.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BackupRestoreRequestDto {

    @NotNull(message = "Backup ID is required")
    private Long backupId;

    @NotBlank(message = "Restore mode is required (REPLACE or ADD)")
    private String restoreMode; // REPLACE, ADD

    private List<String> selectedCategories; // Selective restore categories

    private boolean isTestRestore;
}
