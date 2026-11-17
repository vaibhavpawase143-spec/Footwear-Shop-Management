package com.footwear.saas.modules.backup.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StaffBackupPermissionDto {
    private Long userId;
    private String username;
    private String fullName;
    private boolean canViewHistory;
    private boolean canManualBackup;
    private boolean canDownload;
    private boolean canRestore;
    private boolean canDelete;
    private boolean canReceiveNotifications;
}
