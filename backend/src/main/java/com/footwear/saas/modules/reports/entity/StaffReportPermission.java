package com.footwear.saas.modules.reports.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

@Entity
@Table(name = "staff_report_permissions", uniqueConstraints = {
        @UniqueConstraint(name = "uk_staff_report_perm_user", columnNames = {"tenant_id", "user_id"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StaffReportPermission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", length = 64, nullable = false)
    private String tenantId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "can_view_sales", nullable = false)
    @Builder.Default
    private Boolean canViewSales = false;

    @Column(name = "can_view_profit", nullable = false)
    @Builder.Default
    private Boolean canViewProfit = false;

    @Column(name = "can_view_expenses", nullable = false)
    @Builder.Default
    private Boolean canViewExpenses = false;

    @Column(name = "can_view_purchases", nullable = false)
    @Builder.Default
    private Boolean canViewPurchases = false;

    @Column(name = "can_view_collections", nullable = false)
    @Builder.Default
    private Boolean canViewCollections = false;

    @Column(name = "can_export", nullable = false)
    @Builder.Default
    private Boolean canExport = false;

    @Column(name = "can_create_custom", nullable = false)
    @Builder.Default
    private Boolean canCreateCustom = false;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
