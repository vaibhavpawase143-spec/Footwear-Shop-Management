package com.footwear.saas.modules.catalog.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "size_conversions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SizeConversion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "from_size_id", nullable = false)
    private FootwearSize fromSize;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "to_size_id", nullable = false)
    private FootwearSize toSize;

    @Column(name = "notes", length = 100)
    private String notes;
}

