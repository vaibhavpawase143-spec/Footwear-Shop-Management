package com.footwear.saas.modules.catalog.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SizeConversionDto {
    private Long id;
    private Long fromSizeId;
    private String fromSystemCode;
    private String fromSizeValue;
    private Long toSizeId;
    private String toSystemCode;
    private String toSizeValue;
    private String notes;
}

