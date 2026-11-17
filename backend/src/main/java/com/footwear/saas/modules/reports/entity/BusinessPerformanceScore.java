package com.footwear.saas.modules.reports.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "business_performance_scores", uniqueConstraints = {
        @UniqueConstraint(name = "uk_perf_scores_tenant_date", columnNames = {"tenant_id", "score_date"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BusinessPerformanceScore {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", length = 64, nullable = false)
    private String tenantId;

    @Column(name = "total_score", nullable = false)
    private Integer totalScore;

    @Column(name = "sales_score", nullable = false)
    private Integer salesScore;

    @Column(name = "profit_score", nullable = false)
    private Integer profitScore;

    @Column(name = "inventory_score", nullable = false)
    private Integer inventoryScore;

    @Column(name = "customer_score", nullable = false)
    private Integer customerScore;

    @Column(name = "expense_score", nullable = false)
    private Integer expenseScore;

    @Column(name = "previous_score")
    private Integer previousScore;

    @Column(name = "score_change", precision = 5, scale = 2)
    private BigDecimal scoreChange;

    @Column(name = "score_date", nullable = false)
    private LocalDate scoreDate;

    @Column(name = "metrics_snapshot", columnDefinition = "TEXT")
    private String metricsSnapshot;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
