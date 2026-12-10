package com.footwear.saas.modules.returns.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.pos.entity.Sale;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "returns")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProductReturn {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", length = 64, nullable = false)
    private String tenantId;

    @Column(name = "processed_location_id", nullable = false)
    private Long processedLocationId;

    @Column(name = "return_number", length = 100, nullable = false)
    private String returnNumber;

    @Column(name = "return_type", length = 30, nullable = false)
    private String returnType; // "RETURN" or "EXCHANGE"

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sale_id", nullable = false)
    private Sale sale;

    @Column(name = "original_sale_number", length = 100, nullable = false)
    private String originalSaleNumber;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "processed_by_id", nullable = false)
    private User processedBy;

    @Column(name = "processed_by_name", length = 100, nullable = false)
    private String processedByName;

    @Column(name = "customer_name", length = 100)
    private String customerName;

    @Column(name = "customer_phone", length = 50)
    private String customerPhone;

    @Column(name = "total_return_amount", precision = 12, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal totalReturnAmount = BigDecimal.ZERO;

    @Column(name = "replacement_total_amount", precision = 12, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal replacementTotalAmount = BigDecimal.ZERO;

    @Column(name = "net_refund_amount", precision = 12, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal netRefundAmount = BigDecimal.ZERO;

    @Column(name = "additional_payment_amount", precision = 12, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal additionalPaymentAmount = BigDecimal.ZERO;

    @Column(name = "refund_payment_method", length = 30)
    private String refundPaymentMethod;

    @Column(name = "refund_payment_reference", length = 100)
    private String refundPaymentReference;

    @Column(name = "additional_payment_method", length = 30)
    private String additionalPaymentMethod;

    @Column(name = "additional_payment_reference", length = 100)
    private String additionalPaymentReference;

    @Column(name = "reason", length = 255, nullable = false)
    private String reason;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "idempotency_key", length = 100)
    private String idempotencyKey;

    @BatchSize(size = 25)
    @OneToMany(mappedBy = "productReturn", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @JsonIgnore
    @Builder.Default
    private List<ReturnItem> returnItems = new ArrayList<>();

    @BatchSize(size = 25)
    @OneToMany(mappedBy = "productReturn", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @JsonIgnore
    @Builder.Default
    private List<ExchangeItem> exchangeItems = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}

