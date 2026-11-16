package com.footwear.saas.modules.billing.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.footwear.saas.common.exception.ResourceNotFoundException;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.auth.service.AuditLogService;
import com.footwear.saas.modules.billing.dto.BillCustomizationDto;
import com.footwear.saas.modules.billing.dto.LogoUploadResponse;
import com.footwear.saas.modules.billing.dto.UpdateBillCustomizationRequest;
import com.footwear.saas.modules.billing.entity.BillCustomization;
import com.footwear.saas.modules.billing.repository.BillCustomizationRepository;
import com.footwear.saas.multitenancy.TenantContext;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.Base64;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class BillCustomizationService {

    private static final Logger log = LoggerFactory.getLogger(BillCustomizationService.class);
    private static final long MAX_LOGO_SIZE = 1024 * 1024; // 1 MB limit
    private static final Set<String> ALLOWED_IMAGE_TYPES = Set.of(
            "image/png", "image/jpeg", "image/jpg", "image/webp"
    );

    private final BillCustomizationRepository customizationRepository;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;
    private final ObjectMapper objectMapper;

    @Transactional
    public BillCustomizationDto getCustomizationForCurrentTenant() {
        String tenantId = requireTenant();
        return getCustomizationForTenant(tenantId);
    }

    @Transactional
    public BillCustomizationDto getCustomizationForTenant(String tenantId) {
        if (tenantId == null || tenantId.isBlank()) {
            throw new IllegalArgumentException("Tenant ID is required");
        }
        BillCustomization customization = customizationRepository.findByTenantId(tenantId)
                .orElseGet(() -> createDefaultCustomization(tenantId));
        return mapToDto(customization);
    }

    @Transactional
    public BillCustomizationDto updateCustomization(UpdateBillCustomizationRequest req, HttpServletRequest httpRequest) {
        String tenantId = requireTenant();
        BillCustomization customization = customizationRepository.findByTenantId(tenantId)
                .orElseGet(() -> createDefaultCustomization(tenantId));

        if (req.getTemplateName() != null) customization.setTemplateName(req.getTemplateName().trim());
        if (req.getLogoUrl() != null) customization.setLogoUrl(req.getLogoUrl().trim());
        if (req.getLogoPosition() != null) customization.setLogoPosition(req.getLogoPosition().trim().toUpperCase());
        if (req.getLogoSize() != null) customization.setLogoSize(req.getLogoSize().trim().toUpperCase());
        if (req.getPrimaryColor() != null) customization.setPrimaryColor(req.getPrimaryColor().trim());
        if (req.getFontStyle() != null) customization.setFontStyle(req.getFontStyle().trim().toUpperCase());
        if (req.getFontSize() != null) customization.setFontSize(req.getFontSize().trim().toUpperCase());
        if (req.getTextAlignment() != null) customization.setTextAlignment(req.getTextAlignment().trim().toUpperCase());
        if (req.getHeaderMessage() != null) customization.setHeaderMessage(req.getHeaderMessage().trim());
        if (req.getFooterMessage() != null) customization.setFooterMessage(req.getFooterMessage().trim());
        if (req.getThankYouMessage() != null) customization.setThankYouMessage(req.getThankYouMessage().trim());
        if (req.getReturnPolicyText() != null) customization.setReturnPolicyText(req.getReturnPolicyText().trim());

        // Field Visibility Toggles
        if (req.getShowBrand() != null) customization.setShowBrand(req.getShowBrand());
        if (req.getShowArticleNumber() != null) customization.setShowArticleNumber(req.getShowArticleNumber());
        if (req.getShowSku() != null) customization.setShowSku(req.getShowSku());
        if (req.getShowSize() != null) customization.setShowSize(req.getShowSize());
        if (req.getShowColor() != null) customization.setShowColor(req.getShowColor());
        if (req.getShowCustomerDetails() != null) customization.setShowCustomerDetails(req.getShowCustomerDetails());
        if (req.getShowTaxBreakdown() != null) customization.setShowTaxBreakdown(req.getShowTaxBreakdown());
        if (req.getShowMrp() != null) customization.setShowMrp(req.getShowMrp());
        if (req.getShowDiscount() != null) customization.setShowDiscount(req.getShowDiscount());
        if (req.getShowReturnPolicy() != null) customization.setShowReturnPolicy(req.getShowReturnPolicy());

        // QR Code settings
        if (req.getQrPosition() != null) customization.setQrPosition(req.getQrPosition().trim().toUpperCase());
        if (req.getQrSize() != null) customization.setQrSize(req.getQrSize().trim().toUpperCase());
        if (req.getQrCustomText() != null) customization.setQrCustomText(req.getQrCustomText().trim());

        // Print format
        if (req.getDefaultPaperSize() != null) customization.setDefaultPaperSize(req.getDefaultPaperSize().trim().toUpperCase());

        BillCustomization saved = customizationRepository.save(customization);

        User currentUser = getCurrentUser();
        auditLogService.logEvent(
                tenantId,
                currentUser != null ? currentUser.getId() : null,
                currentUser != null ? currentUser.getUsername() : "SYSTEM",
                "BILL_CUSTOMIZATION_UPDATED",
                "Bill template customization updated: " + saved.getTemplateName(),
                httpRequest
        );

        return mapToDto(saved);
    }

    @Transactional
    public BillCustomizationDto resetToDefault(HttpServletRequest httpRequest) {
        String tenantId = requireTenant();
        BillCustomization customization = customizationRepository.findByTenantId(tenantId)
                .orElseGet(() -> createDefaultCustomization(tenantId));

        customization.setTemplateName("Default Footwear Template");
        customization.setLogoPosition("CENTER");
        customization.setLogoSize("MEDIUM");
        customization.setPrimaryColor("#4F46E5");
        customization.setFontStyle("MODERN");
        customization.setFontSize("MEDIUM");
        customization.setTextAlignment("CENTER");
        customization.setHeaderMessage(null);
        customization.setFooterMessage(null);
        customization.setThankYouMessage("आमच्या दुकानाला भेट दिल्याबद्दल धन्यवाद! परत या! / Thank you for shopping with us! Visit again!");
        customization.setReturnPolicyText("वस्तू बदलून मिळण्याची मुदत ७ दिवस राहील. मूळ पावती व बॉक्स आवश्यक. / Goods once sold can be exchanged within 7 days with original bill and box.");
        customization.setShowBrand(true);
        customization.setShowArticleNumber(true);
        customization.setShowSku(true);
        customization.setShowSize(true);
        customization.setShowColor(true);
        customization.setShowCustomerDetails(true);
        customization.setShowTaxBreakdown(true);
        customization.setShowMrp(true);
        customization.setShowDiscount(true);
        customization.setShowReturnPolicy(true);
        customization.setQrPosition("TOP_RIGHT");
        customization.setQrSize("MEDIUM");
        customization.setQrCustomText("डिजिटल बिलासाठी स्कॅन करा / Scan for digital bill");
        customization.setDefaultPaperSize("80MM");

        BillCustomization saved = customizationRepository.save(customization);

        User currentUser = getCurrentUser();
        auditLogService.logEvent(
                tenantId,
                currentUser != null ? currentUser.getId() : null,
                currentUser != null ? currentUser.getUsername() : "SYSTEM",
                "BILL_CUSTOMIZATION_RESET",
                "Bill template customization reset to default layout",
                httpRequest
        );

        return mapToDto(saved);
    }

    @Transactional
    public LogoUploadResponse uploadLogo(MultipartFile file, HttpServletRequest httpRequest) {
        String tenantId = requireTenant();

        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("No logo file uploaded");
        }

        if (file.getSize() > MAX_LOGO_SIZE) {
            throw new IllegalArgumentException("Logo file exceeds maximum size of 1 MB");
        }

        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_IMAGE_TYPES.contains(contentType.toLowerCase())) {
            throw new IllegalArgumentException("Unsupported image format. Allowed formats: PNG, JPEG, WEBP");
        }

        try {
            byte[] bytes = file.getBytes();
            // Validate image structure using ImageIO to reject malformed/executable files
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes));
            if (image == null) {
                throw new IllegalArgumentException("The uploaded file is not a valid image");
            }

            String base64Data = Base64.getEncoder().encodeToString(bytes);
            String dataUrl = "data:" + contentType + ";base64," + base64Data;

            BillCustomization customization = customizationRepository.findByTenantId(tenantId)
                    .orElseGet(() -> createDefaultCustomization(tenantId));
            customization.setLogoUrl(dataUrl);
            customizationRepository.save(customization);

            User currentUser = getCurrentUser();
            auditLogService.logEvent(
                    tenantId,
                    currentUser != null ? currentUser.getId() : null,
                    currentUser != null ? currentUser.getUsername() : "SYSTEM",
                    "BILL_LOGO_UPLOADED",
                    "Uploaded custom shop logo: " + file.getOriginalFilename() + " (" + file.getSize() + " bytes)",
                    httpRequest
            );

            return LogoUploadResponse.builder()
                    .logoUrl(dataUrl)
                    .fileName(file.getOriginalFilename())
                    .fileSize(file.getSize())
                    .contentType(contentType)
                    .build();
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            log.error("Failed to process logo upload for tenant {}: {}", tenantId, e.getMessage(), e);
            throw new RuntimeException("Failed to upload and process logo image: " + e.getMessage(), e);
        }
    }

    public String serializeSnapshot(BillCustomizationDto dto) {
        try {
            return objectMapper.writeValueAsString(dto);
        } catch (Exception e) {
            log.warn("Failed to serialize bill customization snapshot: {}", e.getMessage());
            return null;
        }
    }

    public BillCustomizationDto deserializeSnapshot(String json) {
        if (json == null || json.isBlank()) return null;
        try {
            return objectMapper.readValue(json, BillCustomizationDto.class);
        } catch (Exception e) {
            log.warn("Failed to deserialize bill customization snapshot: {}", e.getMessage());
            return null;
        }
    }

    private BillCustomization createDefaultCustomization(String tenantId) {
        return customizationRepository.findByTenantId(tenantId).orElseGet(() -> {
            BillCustomization customization = BillCustomization.builder()
                    .tenantId(tenantId)
                    .templateName("Default Footwear Template")
                    .logoPosition("CENTER")
                    .logoSize("MEDIUM")
                    .primaryColor("#4F46E5")
                    .fontStyle("MODERN")
                    .fontSize("MEDIUM")
                    .textAlignment("CENTER")
                    .thankYouMessage("आमच्या दुकानाला भेट दिल्याबद्दल धन्यवाद! परत या! / Thank you for shopping with us! Visit again!")
                    .returnPolicyText("वस्तू बदलून मिळण्याची मुदत ७ दिवस राहील. मूळ पावती व बॉक्स आवश्यक. / Goods once sold can be exchanged within 7 days with original bill and box.")
                    .showBrand(true)
                    .showArticleNumber(true)
                    .showSku(true)
                    .showSize(true)
                    .showColor(true)
                    .showCustomerDetails(true)
                    .showTaxBreakdown(true)
                    .showMrp(true)
                    .showDiscount(true)
                    .showReturnPolicy(true)
                    .qrPosition("TOP_RIGHT")
                    .qrSize("MEDIUM")
                    .qrCustomText("डिजिटल बिलासाठी स्कॅन करा / Scan for digital bill")
                    .defaultPaperSize("80MM")
                    .build();
            return customizationRepository.save(customization);
        });
    }

    public BillCustomizationDto mapToDto(BillCustomization entity) {
        if (entity == null) return null;
        return BillCustomizationDto.builder()
                .id(entity.getId())
                .tenantId(entity.getTenantId())
                .templateName(entity.getTemplateName())
                .logoUrl(entity.getLogoUrl())
                .logoPosition(entity.getLogoPosition())
                .logoSize(entity.getLogoSize())
                .primaryColor(entity.getPrimaryColor())
                .fontStyle(entity.getFontStyle())
                .fontSize(entity.getFontSize())
                .textAlignment(entity.getTextAlignment())
                .headerMessage(entity.getHeaderMessage())
                .footerMessage(entity.getFooterMessage())
                .thankYouMessage(entity.getThankYouMessage())
                .returnPolicyText(entity.getReturnPolicyText())
                .showBrand(entity.getShowBrand())
                .showArticleNumber(entity.getShowArticleNumber())
                .showSku(entity.getShowSku())
                .showSize(entity.getShowSize())
                .showColor(entity.getShowColor())
                .showCustomerDetails(entity.getShowCustomerDetails())
                .showTaxBreakdown(entity.getShowTaxBreakdown())
                .showMrp(entity.getShowMrp())
                .showDiscount(entity.getShowDiscount())
                .showReturnPolicy(entity.getShowReturnPolicy())
                .qrPosition(entity.getQrPosition())
                .qrSize(entity.getQrSize())
                .qrCustomText(entity.getQrCustomText())
                .defaultPaperSize(entity.getDefaultPaperSize())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private String requireTenant() {
        String tenantId = TenantContext.getTenantId();
        if (tenantId == null || tenantId.isBlank()) {
            throw new IllegalStateException("Tenant context is missing");
        }
        return tenantId;
    }

    private User getCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getName() != null) {
            return userRepository.findByUsername(auth.getName()).orElse(null);
        }
        return null;
    }
}
