package com.footwear.saas.modules.backup.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateBackupRequestDto {
    private String backupType; // FULL, SELECTIVE
    private List<String> dataCategories; // CATALOG, INVENTORY, SALES, RETURNS, SETTINGS
    private Long templateId;
}
