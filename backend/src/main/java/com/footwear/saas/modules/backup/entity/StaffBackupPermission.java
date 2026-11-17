package com.footwear.saas.modules.backup.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

@Entity
@Table(name = "staff_backup_permissions", uniqueConstraints = {
        @UniqueConstraint(name = "uk_staff_backup_perm_user", columnNames = {"tenant_id", "user_id"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StaffBackupPermission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", length = 64, nullable = false)
    private String tenantId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "can_view_history", nullable = false)
    @Builder.Default
    private Boolean canViewHistory = false;

    @Column(name = "can_manual_backup", nullable = false)
    @Builder.Default
    private Boolean canManualBackup = false;

    @Column(name = "can_download", nullable = false)
    @Builder.Default
    private Boolean canDownload = false;

    @Column(name = "can_restore", nullable = false)
    @Builder.Default
    private Boolean canRestore = false;

    @Column(name = "can_delete", nullable = false)
    @Builder.Default
    private Boolean canDelete = false;

    @Column(name = "can_receive_notifications", nullable = false)
    @Builder.Default
    private Boolean canReceiveNotifications = false;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
