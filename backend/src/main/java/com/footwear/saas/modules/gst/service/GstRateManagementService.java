package com.footwear.saas.modules.gst.service;

import com.footwear.saas.modules.catalog.entity.Category;
import com.footwear.saas.modules.catalog.entity.Product;
import com.footwear.saas.modules.catalog.repository.CategoryRepository;
import com.footwear.saas.modules.catalog.repository.ProductRepository;
import com.footwear.saas.modules.gst.dto.CreateCustomRateDto;
import com.footwear.saas.modules.gst.dto.GstCategorySettingDto;
import com.footwear.saas.modules.gst.dto.GstProductSettingDto;
import com.footwear.saas.modules.gst.dto.GstRateDto;
import com.footwear.saas.modules.gst.entity.GstCategorySetting;
import com.footwear.saas.modules.gst.entity.GstProductSetting;
import com.footwear.saas.modules.gst.entity.GstRate;
import com.footwear.saas.modules.gst.entity.GstRateHistory;
import com.footwear.saas.modules.gst.repository.GstCategorySettingRepository;
import com.footwear.saas.modules.gst.repository.GstProductSettingRepository;
import com.footwear.saas.modules.gst.repository.GstRateHistoryRepository;
import com.footwear.saas.modules.gst.repository.GstRateRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class GstRateManagementService {

    private final GstRateRepository rateRepository;
    private final GstCategorySettingRepository categorySettingRepository;
    private final GstProductSettingRepository productSettingRepository;
    private final GstRateHistoryRepository rateHistoryRepository;
    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;

    @Transactional(readOnly = true)
    public List<GstRateDto> getAvailableRates(String tenantId) {
        return rateRepository.findActiveRatesForTenant(tenantId).stream()
                .map(this::toRateDto)
                .collect(Collectors.toList());
    }

    @Transactional
    public GstRateDto createCustomRate(String tenantId, CreateCustomRateDto request, String performedBy) {
        Optional<GstRate> existing = rateRepository.findByRatePercentageAndTenantId(request.getRatePercentage(), tenantId);
        if (existing.isPresent()) {
            throw new IllegalArgumentException("A GST rate of " + request.getRatePercentage() + "% already exists");
        }

        BigDecimal half = request.getRatePercentage().divide(BigDecimal.valueOf(2), 2, RoundingMode.HALF_UP);
        GstRate rate = GstRate.builder()
                .tenantId(tenantId)
                .rateCode("GST_" + request.getRatePercentage().stripTrailingZeros().toPlainString().replace(".", "_"))
                .ratePercentage(request.getRatePercentage())
                .cgstRate(half)
                .sgstRate(half)
                .igstRate(request.getRatePercentage())
                .description(request.getDisplayName())
                .isActive(true)
                .build();

        GstRate saved = rateRepository.save(rate);
        return toRateDto(saved);
    }

    @Transactional(readOnly = true)
    public Optional<GstCategorySettingDto> getCategorySetting(String tenantId, Long categoryId) {
        return categorySettingRepository.findByTenantIdAndCategoryId(tenantId, categoryId)
                .map(this::toCategoryDto);
    }

    @Transactional(readOnly = true)
    public List<GstCategorySettingDto> getAllCategorySettings(String tenantId) {
        return categorySettingRepository.findByTenantId(tenantId).stream()
                .map(this::toCategoryDto)
                .collect(Collectors.toList());
    }

    @Transactional
    public GstCategorySettingDto saveCategorySetting(String tenantId, Long categoryId, String hsnCode, Long gstRateId, String performedBy) {
        Category category = categoryRepository.findById(categoryId).orElse(null);
        BigDecimal rateVal = null;
        if (gstRateId != null) {
            rateVal = rateRepository.findById(gstRateId).map(GstRate::getRatePercentage).orElse(new BigDecimal("12.00"));
        }

        GstCategorySetting setting = categorySettingRepository.findByTenantIdAndCategoryId(tenantId, categoryId)
                .orElseGet(() -> GstCategorySetting.builder()
                        .tenantId(tenantId)
                        .category(category)
                        .build());

        String oldHsn = setting.getHsnCode();
        BigDecimal oldRateVal = setting.getGstRate();

        setting.setCategory(category);
        setting.setHsnCode(hsnCode != null ? hsnCode.trim() : "6403");
        if (rateVal != null) {
            setting.setGstRate(rateVal);
        }

        GstCategorySetting saved = categorySettingRepository.save(setting);

        GstRateHistory history = GstRateHistory.builder()
                .tenantId(tenantId)
                .targetType("CATEGORY")
                .targetId(categoryId)
                .oldHsnCode(oldHsn)
                .newHsnCode(setting.getHsnCode())
                .oldGstRate(oldRateVal)
                .newGstRate(setting.getGstRate())
                .effectiveDate(LocalDate.now())
                .changedBy(performedBy)
                .reason("Category GST setting updated")
                .build();
        rateHistoryRepository.save(history);

        return toCategoryDto(saved);
    }

    @Transactional(readOnly = true)
    public Optional<GstProductSettingDto> getProductSetting(String tenantId, Long productId) {
        return productSettingRepository.findByTenantIdAndProductId(tenantId, productId)
                .map(this::toProductDto);
    }

    @Transactional
    public GstProductSettingDto saveProductSetting(
            String tenantId, Long productId, String hsnOverride, Long rateIdOverride, String calculationModeOverride, String performedBy) {
        Product product = productRepository.findById(productId).orElse(null);
        BigDecimal rateVal = null;
        if (rateIdOverride != null) {
            rateVal = rateRepository.findById(rateIdOverride).map(GstRate::getRatePercentage).orElse(null);
        }

        GstProductSetting setting = productSettingRepository.findByTenantIdAndProductId(tenantId, productId)
                .orElseGet(() -> GstProductSetting.builder()
                        .tenantId(tenantId)
                        .product(product)
                        .build());

        String oldHsn = setting.getHsnCodeOverride();
        BigDecimal oldRateVal = setting.getGstRateOverride();

        setting.setProduct(product);
        setting.setHsnCodeOverride(hsnOverride != null && !hsnOverride.isBlank() ? hsnOverride.trim() : null);
        setting.setGstRateOverride(rateVal);
        setting.setTaxModeOverride(calculationModeOverride != null ? calculationModeOverride.toUpperCase() : "INHERIT_SHOP");

        GstProductSetting saved = productSettingRepository.save(setting);

        GstRateHistory history = GstRateHistory.builder()
                .tenantId(tenantId)
                .targetType("PRODUCT")
                .targetId(productId)
                .oldHsnCode(oldHsn)
                .newHsnCode(setting.getHsnCodeOverride())
                .oldGstRate(oldRateVal)
                .newGstRate(rateVal)
                .effectiveDate(LocalDate.now())
                .changedBy(performedBy)
                .reason("Product GST override updated")
                .build();
        rateHistoryRepository.save(history);

        return toProductDto(saved);
    }

    @Transactional(readOnly = true)
    public BigDecimal resolveEffectiveRate(String tenantId, Long productId, Long categoryId) {
        if (productId != null) {
            Optional<GstProductSetting> prodSetting = productSettingRepository.findByTenantIdAndProductId(tenantId, productId);
            if (prodSetting.isPresent() && prodSetting.get().getGstRateOverride() != null) {
                return prodSetting.get().getGstRateOverride();
            }
        }

        if (categoryId != null) {
            Optional<GstCategorySetting> catSetting = categorySettingRepository.findByTenantIdAndCategoryId(tenantId, categoryId);
            if (catSetting.isPresent() && catSetting.get().getGstRate() != null) {
                return catSetting.get().getGstRate();
            }
        }

        return new BigDecimal("12.00");
    }

    @Transactional(readOnly = true)
    public String resolveEffectiveHsn(String tenantId, Long productId, Long categoryId) {
        if (productId != null) {
            Optional<GstProductSetting> prodSetting = productSettingRepository.findByTenantIdAndProductId(tenantId, productId);
            if (prodSetting.isPresent() && prodSetting.get().getHsnCodeOverride() != null && !prodSetting.get().getHsnCodeOverride().isBlank()) {
                return prodSetting.get().getHsnCodeOverride();
            }
        }

        if (categoryId != null) {
            Optional<GstCategorySetting> catSetting = categorySettingRepository.findByTenantIdAndCategoryId(tenantId, categoryId);
            if (catSetting.isPresent() && catSetting.get().getHsnCode() != null && !catSetting.get().getHsnCode().isBlank()) {
                return catSetting.get().getHsnCode();
            }
        }

        return "6403";
    }

    private GstRateDto toRateDto(GstRate rate) {
        return GstRateDto.builder()
                .rateId(rate.getId())
                .tenantId(rate.getTenantId())
                .ratePercentage(rate.getRatePercentage())
                .displayName(rate.getDescription())
                .isStandard(rate.getTenantId() == null)
                .isActive(rate.getIsActive())
                .build();
    }

    private GstCategorySettingDto toCategoryDto(GstCategorySetting setting) {
        return GstCategorySettingDto.builder()
                .categorySettingId(setting.getId())
                .tenantId(setting.getTenantId())
                .categoryId(setting.getCategory() != null ? setting.getCategory().getId() : null)
                .categoryName(setting.getCategory() != null ? setting.getCategory().getName() : null)
                .hsnCode(setting.getHsnCode())
                .ratePercentage(setting.getGstRate())
                .isEnabled(true)
                .build();
    }

    private GstProductSettingDto toProductDto(GstProductSetting setting) {
        return GstProductSettingDto.builder()
                .productSettingId(setting.getId())
                .tenantId(setting.getTenantId())
                .productId(setting.getProduct() != null ? setting.getProduct().getId() : null)
                .productName(setting.getProduct() != null ? setting.getProduct().getName() : null)
                .hsnCodeOverride(setting.getHsnCodeOverride())
                .ratePercentageOverride(setting.getGstRateOverride())
                .calculationModeOverride(setting.getTaxModeOverride())
                .isEnabled(true)
                .build();
    }
}
