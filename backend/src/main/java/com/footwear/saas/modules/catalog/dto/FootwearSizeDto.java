package com.footwear.saas.modules.catalog.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FootwearSizeDto {
    private Long id;
    private Long systemId;
    private String systemCode;
    private String sizeValue;
    private Integer sortOrder;
    private String gender;
}

