package com.footwear.saas.modules.catalog.dto;

import lombok.*;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BrandDto {
    private Long id;
    private String name;
    private String code;
    private String description;
    private String logoUrl;
    private String website;
    private Boolean isActive;
    private Instant createdAt;
    private Instant updatedAt;
}

