package com.footwear.saas.modules.returns.entity;

import com.footwear.saas.modules.catalog.entity.ProductVariant;
import com.footwear.saas.modules.pos.entity.SaleItem;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "return_items")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReturnItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "return_id", nullable = false)
    private ProductReturn productReturn;

    @Column(name = "tenant_id", length = 64, nullable = false)
    private String tenantId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sale_item_id", nullable = false)
    private SaleItem saleItem;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "returned_variant_id", nullable = false)
    private ProductVariant returnedVariant;

    @Column(name = "product_name", length = 200, nullable = false)
    private String productName;

    @Column(name = "article_number", length = 100, nullable = false)
    private String articleNumber;

    @Column(name = "brand_name", length = 100)
    private String brandName;

    @Column(name = "size_system", length = 20, nullable = false)
    private String sizeSystem;

    @Column(name = "size_value", length = 20, nullable = false)
    private String sizeValue;

    @Column(name = "color", length = 50, nullable = false)
    private String color;

    @Column(name = "sku", length = 100, nullable = false)
    private String sku;

    @Column(name = "quantity", nullable = false)
    private Integer quantity;

    @Column(name = "unit_price", precision = 12, scale = 2, nullable = false)
    private BigDecimal unitPrice;

    @Column(name = "total_refund_amount", precision = 12, scale = 2, nullable = false)
    private BigDecimal totalRefundAmount;

    @Column(name = "item_condition", length = 30, nullable = false)
    private String itemCondition; // RESALABLE, DAMAGED, DEFECTIVE

    @Column(name = "restocked", nullable = false)
    @Builder.Default
    private Boolean restocked = false;

    @Column(name = "condition_notes", length = 255)
    private String conditionNotes;
}

