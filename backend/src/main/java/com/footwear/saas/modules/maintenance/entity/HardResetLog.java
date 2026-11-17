package com.footwear.saas.modules.maintenance.entity;

import com.footwear.saas.modules.backup.entity.BackupRecord;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

@Entity
@Table(name = "hard_reset_logs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HardResetLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", length = 64, nullable = false)
    private String tenantId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pre_reset_backup_id")
    private BackupRecord preResetBackup;

    @Column(name = "records_deleted_summary", columnDefinition = "TEXT", nullable = false)
    private String recordsDeletedSummary;

    @Column(name = "confirmation_phrase", length = 50, nullable = false)
    private String confirmationPhrase;

    @Column(name = "status", length = 30, nullable = false)
    @Builder.Default
    private String status = "COMPLETED";

    @Column(name = "initiated_by", length = 100, nullable = false)
    private String initiatedBy;

    @Column(name = "admin_notification_sent", nullable = false)
    @Builder.Default
    private Boolean adminNotificationSent = false;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
