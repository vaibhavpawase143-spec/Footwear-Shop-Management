package com.footwear.saas.modules.catalog.dto;

import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateBrandRequest {

    @Size(max = 100, message = "Brand name must not exceed 100 characters")
    private String name;

    @Size(max = 50, message = "Brand code must not exceed 50 characters")
    private String code;

    @Size(max = 500, message = "Description must not exceed 500 characters")
    private String description;

    @Size(max = 500, message = "Logo URL must not exceed 500 characters")
    private String logoUrl;

    @Size(max = 255, message = "Website must not exceed 255 characters")
    private String website;

    private Boolean isActive;
}

