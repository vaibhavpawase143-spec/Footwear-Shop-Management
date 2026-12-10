package com.footwear.saas.modules.reports.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

@Entity
@Table(name = "scheduled_reports")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ScheduledReport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", length = 64, nullable = false)
    private String tenantId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "report_id")
    @com.fasterxml.jackson.annotation.JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
    private SavedReport report;

    @Column(name = "report_name", length = 150, nullable = false)
    private String reportName;

    @Column(name = "frequency", length = 20, nullable = false)
    private String frequency; // DAILY, WEEKLY, MONTHLY

    @Column(name = "delivery_time_ist", length = 10, nullable = false)
    @Builder.Default
    private String deliveryTimeIst = "09:00";

    @Column(name = "recipient_email", length = 150, nullable = false)
    private String recipientEmail;

    @Column(name = "export_format", length = 20, nullable = false)
    @Builder.Default
    private String exportFormat = "PDF"; // PDF, EXCEL

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "last_run_at")
    private Instant lastRunAt;

    @Column(name = "next_run_at")
    private Instant nextRunAt;

    @Column(name = "last_status", length = 30, nullable = false)
    @Builder.Default
    private String lastStatus = "PENDING"; // PENDING, SUCCESS, FAILED

    @Column(name = "last_error", columnDefinition = "TEXT")
    private String lastError;

    @Column(name = "created_by", length = 100, nullable = false)
    private String createdBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
