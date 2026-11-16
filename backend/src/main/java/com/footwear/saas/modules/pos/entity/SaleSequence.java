package com.footwear.saas.modules.pos.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "sale_sequences")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SaleSequence {

    @Id
    @Column(name = "tenant_id", length = 64, nullable = false)
    private String tenantId;

    @Column(name = "last_number", nullable = false)
    @Builder.Default
    private Long lastNumber = 0L;

    @Column(name = "prefix", length = 20, nullable = false)
    @Builder.Default
    private String prefix = "INV";
}

