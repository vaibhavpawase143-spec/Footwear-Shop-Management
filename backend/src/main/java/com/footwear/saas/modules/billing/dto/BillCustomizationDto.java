package com.footwear.saas.modules.billing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BillCustomizationDto {
    private Long id;
    private String tenantId;
    private String templateName;
    private String logoUrl;
    private String logoPosition;
    private String logoSize;
    private String primaryColor;
    private String fontStyle;
    private String fontSize;
    private String textAlignment;
    private String headerMessage;
    private String footerMessage;
    private String thankYouMessage;
    private String returnPolicyText;
    private Boolean showBrand;
    private Boolean showArticleNumber;
    private Boolean showSku;
    private Boolean showSize;
    private Boolean showColor;
    private Boolean showCustomerDetails;
    private Boolean showTaxBreakdown;
    private Boolean showMrp;
    private Boolean showDiscount;
    private Boolean showReturnPolicy;
    private String qrPosition;
    private String qrSize;
    private String qrCustomText;
    private String defaultPaperSize;
    private Instant updatedAt;
}

