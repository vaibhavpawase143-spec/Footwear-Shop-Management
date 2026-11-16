package com.footwear.saas.modules.catalog.dto;

import lombok.*;

import java.time.Instant;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CategoryDto {
    private Long id;
    private String name;
    private String code;
    private String description;
    private Long parentId;
    private String parentName;
    private Boolean isActive;
    private List<CategoryDto> subcategories;
    private Instant createdAt;
    private Instant updatedAt;
}
