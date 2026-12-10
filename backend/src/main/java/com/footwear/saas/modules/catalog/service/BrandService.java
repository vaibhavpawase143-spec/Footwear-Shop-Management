package com.footwear.saas.modules.catalog.service;

import com.footwear.saas.modules.catalog.dto.BrandDto;
import com.footwear.saas.modules.catalog.dto.CreateBrandRequest;
import com.footwear.saas.modules.catalog.dto.UpdateBrandRequest;
import com.footwear.saas.modules.catalog.entity.Brand;
import com.footwear.saas.modules.catalog.repository.BrandRepository;
import com.footwear.saas.multitenancy.TenantContext;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
@Transactional
public class BrandService {

    private final BrandRepository brandRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.footwear.saas.modules.reports.cache.ReportCacheInvalidator reportCacheInvalidator;

    public BrandService(BrandRepository brandRepository) {
        this.brandRepository = brandRepository;
    }

    public BrandDto createBrand(CreateBrandRequest request) {
        String tenantId = requireTenantId();

        if (brandRepository.existsByTenantIdAndNameIgnoreCase(tenantId, request.getName().trim())) {
            throw new IllegalArgumentException("A brand with name '" + request.getName() + "' already exists for this shop.");
        }
        if (brandRepository.existsByTenantIdAndCodeIgnoreCase(tenantId, request.getCode().trim())) {
            throw new IllegalArgumentException("A brand with code '" + request.getCode() + "' already exists for this shop.");
        }

        Brand brand = Brand.builder()
                .tenantId(tenantId)
                .name(request.getName().trim())
                .code(request.getCode().trim().toUpperCase())
                .description(request.getDescription())
                .logoUrl(request.getLogoUrl())
                .website(request.getWebsite())
                .isActive(true)
                .build();

        Brand saved = brandRepository.save(brand);
        if (reportCacheInvalidator != null) {
            reportCacheInvalidator.invalidateAfterCommit(
                    saved.getTenantId(),
                    com.footwear.saas.modules.reports.cache.CacheDomain.CATALOG
            );
        }
        return mapToDto(saved);
    }

    public BrandDto updateBrand(Long id, UpdateBrandRequest request) {
        String tenantId = requireTenantId();
        Brand brand = brandRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Brand not found or does not belong to this shop: " + id));

        if (StringUtils.hasText(request.getName()) && !request.getName().trim().equalsIgnoreCase(brand.getName())) {
            if (brandRepository.existsByTenantIdAndNameIgnoreCaseAndIdNot(tenantId, request.getName().trim(), id)) {
                throw new IllegalArgumentException("Another brand with name '" + request.getName() + "' already exists.");
            }
            brand.setName(request.getName().trim());
        }

        if (StringUtils.hasText(request.getCode()) && !request.getCode().trim().equalsIgnoreCase(brand.getCode())) {
            if (brandRepository.existsByTenantIdAndCodeIgnoreCaseAndIdNot(tenantId, request.getCode().trim(), id)) {
                throw new IllegalArgumentException("Another brand with code '" + request.getCode() + "' already exists.");
            }
            brand.setCode(request.getCode().trim().toUpperCase());
        }

        if (request.getDescription() != null) {
            brand.setDescription(request.getDescription());
        }
        if (request.getLogoUrl() != null) {
            brand.setLogoUrl(request.getLogoUrl());
        }
        if (request.getWebsite() != null) {
            brand.setWebsite(request.getWebsite());
        }
        if (request.getIsActive() != null) {
            brand.setIsActive(request.getIsActive());
        }

        Brand saved = brandRepository.save(brand);
        if (reportCacheInvalidator != null) {
            reportCacheInvalidator.invalidateAfterCommit(
                    saved.getTenantId(),
                    com.footwear.saas.modules.reports.cache.CacheDomain.CATALOG
            );
        }
        return mapToDto(saved);
    }

    @Transactional(readOnly = true)
    public BrandDto getBrand(Long id) {
        String tenantId = requireTenantId();
        Brand brand = brandRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Brand not found: " + id));
        return mapToDto(brand);
    }

    @Transactional(readOnly = true)
    public List<BrandDto> listAllActiveBrands() {
        String tenantId = requireTenantId();
        return brandRepository.findAllByTenantIdAndIsActiveTrueOrderByNameAsc(tenantId)
                .stream()
                .map(this::mapToDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public Page<BrandDto> listBrands(Pageable pageable) {
        String tenantId = requireTenantId();
        return brandRepository.findAllByTenantIdOrderByNameAsc(tenantId, pageable)
                .map(this::mapToDto);
    }

    public BrandDto toggleBrandStatus(Long id) {
        String tenantId = requireTenantId();
        Brand brand = brandRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Brand not found: " + id));
        brand.setIsActive(!Boolean.TRUE.equals(brand.getIsActive()));
        Brand saved = brandRepository.save(brand);
        if (reportCacheInvalidator != null) {
            reportCacheInvalidator.invalidateAfterCommit(
                    saved.getTenantId(),
                    com.footwear.saas.modules.reports.cache.CacheDomain.CATALOG
            );
        }
        return mapToDto(saved);
    }

    private String requireTenantId() {
        String tenantId = TenantContext.getTenantId();
        if (!StringUtils.hasText(tenantId)) {
            throw new IllegalStateException("Tenant context is required for brand operations");
        }
        return tenantId;
    }

    public BrandDto mapToDto(Brand brand) {
        return BrandDto.builder()
                .id(brand.getId())
                .name(brand.getName())
                .code(brand.getCode())
                .description(brand.getDescription())
                .logoUrl(brand.getLogoUrl())
                .website(brand.getWebsite())
                .isActive(brand.getIsActive())
                .createdAt(brand.getCreatedAt())
                .updatedAt(brand.getUpdatedAt())
                .build();
    }
}

