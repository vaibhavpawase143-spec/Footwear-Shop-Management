package com.footwear.saas.modules.billing.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateBillCustomizationRequest {

    @Size(max = 100, message = "Template name must not exceed 100 characters")
    private String templateName;

    private String logoUrl;

    @Pattern(regexp = "^(LEFT|CENTER|RIGHT)$", message = "Logo position must be LEFT, CENTER, or RIGHT")
    private String logoPosition;

    @Pattern(regexp = "^(SMALL|MEDIUM|LARGE)$", message = "Logo size must be SMALL, MEDIUM, or LARGE")
    private String logoSize;

    @Pattern(regexp = "^#(?:[0-9a-fA-F]{3}){1,2}$", message = "Primary color must be a valid hex color code (e.g. #4F46E5)")
    private String primaryColor;

    @Pattern(regexp = "^(MODERN|CLASSIC|MONOSPACE)$", message = "Font style must be MODERN, CLASSIC, or MONOSPACE")
    private String fontStyle;

    @Pattern(regexp = "^(SMALL|MEDIUM|LARGE)$", message = "Font size must be SMALL, MEDIUM, or LARGE")
    private String fontSize;

    @Pattern(regexp = "^(LEFT|CENTER)$", message = "Text alignment must be LEFT or CENTER")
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

    @Pattern(regexp = "^(TOP_RIGHT|BOTTOM_CENTER|BOTTOM_LEFT|BOTTOM_RIGHT)$", message = "QR position must be TOP_RIGHT, BOTTOM_CENTER, BOTTOM_LEFT, or BOTTOM_RIGHT")
    private String qrPosition;

    @Pattern(regexp = "^(SMALL|MEDIUM|LARGE)$", message = "QR size must be SMALL, MEDIUM, or LARGE")
    private String qrSize;

    @Size(max = 255, message = "QR custom text must not exceed 255 characters")
    private String qrCustomText;

    @Pattern(regexp = "^(58MM|80MM|A4)$", message = "Default paper size must be 58MM, 80MM, or A4")
    private String defaultPaperSize;
}

