package com.footwear.saas.modules.gst.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateGstInvoiceRequestDto {
    private Long saleId;
    private String buyerGstin;
    private String buyerLegalName;
    private String buyerTradeName;
    private String buyerAddress;
    private String buyerStateCode;
    private String buyerStateName;
    private String placeOfSupply;
    private Boolean isReverseCharge;
    private List<GstCalculationItemRequestDto> items;
}
