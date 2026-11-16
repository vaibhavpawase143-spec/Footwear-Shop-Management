package com.footwear.saas.modules.catalog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateProductRequest {

    @NotBlank(message = "Product name is required")
    @Size(max = 200, message = "Product name must not exceed 200 characters")
    private String name;

    @NotBlank(message = "Article number is required")
    @Size(max = 100, message = "Article number must not exceed 100 characters")
    private String articleNumber;

    @NotNull(message = "Brand ID is required")
    private Long brandId;

    @NotNull(message = "Category ID is required")
    private Long categoryId;

    private Long subcategoryId;

    private String description;

    @NotBlank(message = "Target gender / audience is required")
    private String gender;

    private String images;

    @Builder.Default
    private String status = "ACTIVE";
}

