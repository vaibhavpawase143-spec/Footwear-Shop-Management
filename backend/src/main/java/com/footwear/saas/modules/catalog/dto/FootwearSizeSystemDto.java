package com.footwear.saas.modules.catalog.dto;

import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FootwearSizeSystemDto {
    private Long id;
    private String code;
    private String name;
    private String region;
    private String description;
    private List<FootwearSizeDto> sizes;
}

