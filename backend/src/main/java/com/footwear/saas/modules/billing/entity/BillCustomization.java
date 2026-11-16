package com.footwear.saas.modules.billing.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

@Entity
@Table(name = "bill_customizations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BillCustomization {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", length = 64, nullable = false, unique = true)
    private String tenantId;

    @Column(name = "template_name", length = 100, nullable = false)
    @Builder.Default
    private String templateName = "Default Footwear Template";

    @Column(name = "logo_url", columnDefinition = "TEXT")
    private String logoUrl;

    @Column(name = "logo_position", length = 20, nullable = false)
    @Builder.Default
    private String logoPosition = "CENTER";

    @Column(name = "logo_size", length = 20, nullable = false)
    @Builder.Default
    private String logoSize = "MEDIUM";

    @Column(name = "primary_color", length = 20, nullable = false)
    @Builder.Default
    private String primaryColor = "#4F46E5";

    @Column(name = "font_style", length = 30, nullable = false)
    @Builder.Default
    private String fontStyle = "MODERN";

    @Column(name = "font_size", length = 20, nullable = false)
    @Builder.Default
    private String fontSize = "MEDIUM";

    @Column(name = "text_alignment", length = 20, nullable = false)
    @Builder.Default
    private String textAlignment = "CENTER";

    @Column(name = "header_message", columnDefinition = "TEXT")
    private String headerMessage;

    @Column(name = "footer_message", columnDefinition = "TEXT")
    private String footerMessage;

    @Column(name = "thank_you_message", columnDefinition = "TEXT")
    @Builder.Default
    private String thankYouMessage = "आमच्या दुकानाला भेट दिल्याबद्दल धन्यवाद! परत या! / Thank you for shopping with us! Visit again!";

    @Column(name = "return_policy_text", columnDefinition = "TEXT")
    @Builder.Default
    private String returnPolicyText = "वस्तू बदलून मिळण्याची मुदत ७ दिवस राहील. मूळ पावती व बॉक्स आवश्यक. / Goods once sold can be exchanged within 7 days with original bill and box.";

    @Column(name = "show_brand", nullable = false)
    @Builder.Default
    private Boolean showBrand = true;

    @Column(name = "show_article_number", nullable = false)
    @Builder.Default
    private Boolean showArticleNumber = true;

    @Column(name = "show_sku", nullable = false)
    @Builder.Default
    private Boolean showSku = true;

    @Column(name = "show_size", nullable = false)
    @Builder.Default
    private Boolean showSize = true;

    @Column(name = "show_color", nullable = false)
    @Builder.Default
    private Boolean showColor = true;

    @Column(name = "show_customer_details", nullable = false)
    @Builder.Default
    private Boolean showCustomerDetails = true;

    @Column(name = "show_tax_breakdown", nullable = false)
    @Builder.Default
    private Boolean showTaxBreakdown = true;

    @Column(name = "show_mrp", nullable = false)
    @Builder.Default
    private Boolean showMrp = true;

    @Column(name = "show_discount", nullable = false)
    @Builder.Default
    private Boolean showDiscount = true;

    @Column(name = "show_return_policy", nullable = false)
    @Builder.Default
    private Boolean showReturnPolicy = true;

    @Column(name = "qr_position", length = 20, nullable = false)
    @Builder.Default
    private String qrPosition = "TOP_RIGHT";

    @Column(name = "qr_size", length = 20, nullable = false)
    @Builder.Default
    private String qrSize = "MEDIUM";

    @Column(name = "qr_custom_text", length = 255)
    @Builder.Default
    private String qrCustomText = "डिजिटल बिलासाठी स्कॅन करा / Scan for digital bill";

    @Column(name = "default_paper_size", length = 20, nullable = false)
    @Builder.Default
    private String defaultPaperSize = "80MM";

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}

