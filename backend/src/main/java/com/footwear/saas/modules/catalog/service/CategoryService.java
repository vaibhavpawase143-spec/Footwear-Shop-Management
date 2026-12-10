package com.footwear.saas.modules.catalog.service;

import com.footwear.saas.common.exception.ResourceConflictException;
import com.footwear.saas.modules.catalog.dto.CategoryDto;
import com.footwear.saas.modules.catalog.dto.CreateCategoryRequest;
import com.footwear.saas.modules.catalog.entity.Category;
import com.footwear.saas.modules.catalog.repository.CategoryRepository;
import com.footwear.saas.multitenancy.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
@Transactional
public class CategoryService {

    private final CategoryRepository categoryRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.footwear.saas.modules.reports.cache.ReportCacheInvalidator reportCacheInvalidator;

    public CategoryService(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    public CategoryDto createCategory(CreateCategoryRequest request) {
        String tenantId = requireTenantId();

        if (categoryRepository.existsByTenantIdAndNameIgnoreCase(tenantId, request.getName().trim())) {
            throw new ResourceConflictException("A category with name '" + request.getName().trim() + "' already exists for this shop.");
        }

        if (categoryRepository.existsByTenantIdAndCodeIgnoreCase(tenantId, request.getCode().trim())) {
            throw new IllegalArgumentException("A category with code '" + request.getCode() + "' already exists for this shop.");
        }

        Category parent = null;
        if (request.getParentId() != null) {
            parent = categoryRepository.findByIdAndTenantId(request.getParentId(), tenantId)
                    .orElseThrow(() -> new IllegalArgumentException("Parent category not found or does not belong to this shop: " + request.getParentId()));
        }

        Category category = Category.builder()
                .tenantId(tenantId)
                .name(request.getName().trim())
                .code(request.getCode().trim().toUpperCase())
                .description(request.getDescription())
                .parent(parent)
                .isActive(true)
                .build();

        Category saved = categoryRepository.save(category);
        if (reportCacheInvalidator != null) {
            reportCacheInvalidator.invalidateAfterCommit(
                    saved.getTenantId(),
                    com.footwear.saas.modules.reports.cache.CacheDomain.CATALOG
            );
        }
        return mapToDto(saved, false);
    }

    @Transactional(readOnly = true)
    public CategoryDto getCategory(Long id) {
        String tenantId = requireTenantId();
        Category category = categoryRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Category not found: " + id));
        return mapToDto(category, true);
    }

    @Transactional(readOnly = true)
    public List<CategoryDto> listCategoryTree() {
        String tenantId = requireTenantId();
        List<Category> rootCategories = categoryRepository.findAllByTenantIdAndParentIsNullOrderByNameAsc(tenantId);
        return rootCategories.stream()
                .map(root -> mapToDtoWithSubcategories(root, tenantId))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CategoryDto> listAllCategories() {
        String tenantId = requireTenantId();
        return categoryRepository.findAllByTenantIdOrderByNameAsc(tenantId)
                .stream()
                .map(c -> mapToDto(c, false))
                .toList();
    }

    public CategoryDto toggleCategoryStatus(Long id) {
        String tenantId = requireTenantId();
        Category category = categoryRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Category not found: " + id));
        category.setIsActive(!Boolean.TRUE.equals(category.getIsActive()));
        Category saved = categoryRepository.save(category);
        if (reportCacheInvalidator != null) {
            reportCacheInvalidator.invalidateAfterCommit(
                    saved.getTenantId(),
                    com.footwear.saas.modules.reports.cache.CacheDomain.CATALOG
            );
        }
        return mapToDto(saved, false);
    }

    private CategoryDto mapToDtoWithSubcategories(Category category, String tenantId) {
        CategoryDto dto = mapToDto(category, false);
        List<Category> subcats = categoryRepository.findAllByTenantIdAndParentIdOrderByNameAsc(tenantId, category.getId());
        dto.setSubcategories(subcats.stream().map(s -> mapToDto(s, false)).toList());
        return dto;
    }

    private String requireTenantId() {
        String tenantId = TenantContext.getTenantId();
        if (!StringUtils.hasText(tenantId)) {
            throw new IllegalStateException("Tenant context is required for category operations");
        }
        return tenantId;
    }

    public CategoryDto mapToDto(Category category, boolean includeSubcategories) {
        CategoryDto dto = CategoryDto.builder()
                .id(category.getId())
                .name(category.getName())
                .code(category.getCode())
                .description(category.getDescription())
                .parentId(category.getParent() != null ? category.getParent().getId() : null)
                .parentName(category.getParent() != null ? category.getParent().getName() : null)
                .isActive(category.getIsActive())
                .createdAt(category.getCreatedAt())
                .updatedAt(category.getUpdatedAt())
                .build();

        if (includeSubcategories && category.getSubcategories() != null) {
            dto.setSubcategories(category.getSubcategories().stream().map(c -> mapToDto(c, false)).toList());
        }
        return dto;
    }
}

