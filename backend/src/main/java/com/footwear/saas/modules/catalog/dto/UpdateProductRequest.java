package com.footwear.saas.modules.catalog.dto;

import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateProductRequest {

    @Size(max = 200, message = "Product name must not exceed 200 characters")
    private String name;

    @Size(max = 100, message = "Article number must not exceed 100 characters")
    private String articleNumber;

    private Long brandId;

    private Long categoryId;

    private Long subcategoryId;

    private String description;

    private String gender;

    private String images;

    private String status;
}

