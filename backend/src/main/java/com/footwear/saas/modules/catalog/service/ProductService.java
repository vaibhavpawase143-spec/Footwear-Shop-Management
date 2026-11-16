package com.footwear.saas.modules.catalog.service;

import com.footwear.saas.modules.catalog.dto.*;
import com.footwear.saas.modules.catalog.entity.Brand;
import com.footwear.saas.modules.catalog.entity.Category;
import com.footwear.saas.modules.catalog.entity.Product;
import com.footwear.saas.modules.catalog.entity.ProductVariant;
import com.footwear.saas.modules.catalog.repository.BrandRepository;
import com.footwear.saas.modules.catalog.repository.CategoryRepository;
import com.footwear.saas.modules.catalog.repository.ProductRepository;
import com.footwear.saas.modules.catalog.repository.ProductVariantRepository;
import com.footwear.saas.multitenancy.TenantContext;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
public class ProductService {

    private final ProductRepository productRepository;
    private final ProductVariantRepository variantRepository;
    private final BrandRepository brandRepository;
    private final CategoryRepository categoryRepository;

    public ProductService(
            ProductRepository productRepository,
            ProductVariantRepository variantRepository,
            BrandRepository brandRepository,
            CategoryRepository categoryRepository) {
        this.productRepository = productRepository;
        this.variantRepository = variantRepository;
        this.brandRepository = brandRepository;
        this.categoryRepository = categoryRepository;
    }

    public ProductDto createProduct(CreateProductRequest request) {
        String tenantId = requireTenantId();

        if (productRepository.existsByTenantIdAndArticleNumberIgnoreCase(tenantId, request.getArticleNumber().trim())) {
            throw new IllegalArgumentException(
                    "A product with article number '" + request.getArticleNumber() + "' already exists for this shop.");
        }

        Brand brand = brandRepository.findByIdAndTenantId(request.getBrandId(), tenantId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Brand not found or does not belong to this shop: " + request.getBrandId()));

        Category category = categoryRepository.findByIdAndTenantId(request.getCategoryId(), tenantId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Category not found or does not belong to this shop: " + request.getCategoryId()));

        Category subcategory = null;
        if (request.getSubcategoryId() != null) {
            subcategory = categoryRepository.findByIdAndTenantId(request.getSubcategoryId(), tenantId)
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Subcategory not found or does not belong to this shop: " + request.getSubcategoryId()));
        }

        Product product = Product.builder()
                .tenantId(tenantId)
                .name(request.getName().trim())
                .articleNumber(request.getArticleNumber().trim().toUpperCase())
                .brand(brand)
                .category(category)
                .subcategory(subcategory)
                .description(request.getDescription())
                .gender(StringUtils.hasText(request.getGender()) ? request.getGender().trim().toUpperCase() : "UNISEX")
                .images(request.getImages())
                .status(StringUtils.hasText(request.getStatus()) ? request.getStatus().trim().toUpperCase() : "ACTIVE")
                .build();

        return mapToDto(productRepository.save(product), false);
    }

    public ProductDto updateProduct(Long id, UpdateProductRequest request) {
        String tenantId = requireTenantId();
        Product product = productRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(
                        () -> new IllegalArgumentException("Product not found or does not belong to this shop: " + id));

        if (StringUtils.hasText(request.getName())) {
            product.setName(request.getName().trim());
        }

        if (StringUtils.hasText(request.getArticleNumber())
                && !request.getArticleNumber().trim().equalsIgnoreCase(product.getArticleNumber())) {
            if (productRepository.existsByTenantIdAndArticleNumberIgnoreCaseAndIdNot(tenantId,
                    request.getArticleNumber().trim(), id)) {
                throw new IllegalArgumentException(
                        "Another product with article number '" + request.getArticleNumber() + "' already exists.");
            }
            product.setArticleNumber(request.getArticleNumber().trim().toUpperCase());
        }

        if (request.getBrandId() != null
                && (product.getBrand() == null || !request.getBrandId().equals(product.getBrand().getId()))) {
            Brand brand = brandRepository.findByIdAndTenantId(request.getBrandId(), tenantId)
                    .orElseThrow(() -> new IllegalArgumentException("Brand not found: " + request.getBrandId()));
            product.setBrand(brand);
        }

        if (request.getCategoryId() != null
                && (product.getCategory() == null || !request.getCategoryId().equals(product.getCategory().getId()))) {
            Category category = categoryRepository.findByIdAndTenantId(request.getCategoryId(), tenantId)
                    .orElseThrow(() -> new IllegalArgumentException("Category not found: " + request.getCategoryId()));
            product.setCategory(category);
        }

        if (request.getSubcategoryId() != null) {
            Category subcategory = categoryRepository.findByIdAndTenantId(request.getSubcategoryId(), tenantId)
                    .orElseThrow(
                            () -> new IllegalArgumentException("Subcategory not found: " + request.getSubcategoryId()));
            product.setSubcategory(subcategory);
        }

        if (request.getDescription() != null) {
            product.setDescription(request.getDescription());
        }
        if (StringUtils.hasText(request.getGender())) {
            product.setGender(request.getGender().trim().toUpperCase());
        }
        if (request.getImages() != null) {
            product.setImages(request.getImages());
        }
        if (StringUtils.hasText(request.getStatus())) {
            product.setStatus(request.getStatus().trim().toUpperCase());
        }

        return mapToDto(productRepository.save(product), false);
    }

    @Transactional(readOnly = true)
    public ProductDto getProduct(Long id) {
        String tenantId = requireTenantId();
        Product product = productRepository.findByIdAndTenantIdWithAssociations(id, tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Product not found: " + id));
        return mapToDto(product, true);
    }

    @Transactional(readOnly = true)
    public Page<ProductDto> searchProducts(ProductFilterCriteria criteria, Pageable pageable) {
        String tenantId = requireTenantId();

        Specification<Product> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            // Enforce tenant isolation strictly
            predicates.add(cb.equal(root.get("tenantId"), tenantId));

            if (criteria != null) {
                if (StringUtils.hasText(criteria.getKeyword())) {
                    String pattern = "%" + criteria.getKeyword().trim().toLowerCase() + "%";
                    Join<Product, Brand> brandJoin = root.join("brand", JoinType.LEFT);
                    Predicate nameMatch = cb.like(cb.lower(root.get("name")), pattern);
                    Predicate articleMatch = cb.like(cb.lower(root.get("articleNumber")), pattern);
                    Predicate brandMatch = cb.like(cb.lower(brandJoin.get("name")), pattern);
                    predicates.add(cb.or(nameMatch, articleMatch, brandMatch));
                }

                if (criteria.getBrandId() != null) {
                    predicates.add(cb.equal(root.get("brand").get("id"), criteria.getBrandId()));
                }

                if (criteria.getCategoryId() != null) {
                    predicates.add(cb.equal(root.get("category").get("id"), criteria.getCategoryId()));
                }

                if (StringUtils.hasText(criteria.getGender())) {
                    predicates.add(cb.equal(cb.upper(root.get("gender")), criteria.getGender().trim().toUpperCase()));
                }

                if (StringUtils.hasText(criteria.getStatus())) {
                    predicates.add(cb.equal(cb.upper(root.get("status")), criteria.getStatus().trim().toUpperCase()));
                }
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        return productRepository.findAll(spec, pageable).map(p -> mapToDto(p, false));
    }

    public void deleteProduct(Long id) {
        String tenantId = requireTenantId();
        Product product = productRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Product not found: " + id));
        productRepository.delete(product);
    }

    private String requireTenantId() {
        String tenantId = TenantContext.getTenantId();
        if (!StringUtils.hasText(tenantId)) {
            throw new IllegalStateException("Tenant context is required for product operations");
        }
        return tenantId;
    }

    public ProductDto mapToDto(Product product, boolean loadVariants) {
        List<ProductVariantDto> variantDtos = null;
        int count = 0;

        if (loadVariants) {
            List<ProductVariant> variants = variantRepository.findAllByProductIdAndTenantId(product.getId(),
                    product.getTenantId());
            variantDtos = variants.stream().map(this::mapVariantToDto).toList();
            count = variantDtos.size();
        } else {
            count = (int) variantRepository.findAllByProductIdAndTenantId(product.getId(), product.getTenantId())
                    .size();
        }

        return ProductDto.builder()
                .id(product.getId())
                .name(product.getName())
                .articleNumber(product.getArticleNumber())
                .brandId(product.getBrand() != null ? product.getBrand().getId() : null)
                .brandName(product.getBrand() != null ? product.getBrand().getName() : null)
                .categoryId(product.getCategory() != null ? product.getCategory().getId() : null)
                .categoryName(product.getCategory() != null ? product.getCategory().getName() : null)
                .subcategoryId(product.getSubcategory() != null ? product.getSubcategory().getId() : null)
                .subcategoryName(product.getSubcategory() != null ? product.getSubcategory().getName() : null)
                .description(product.getDescription())
                .gender(product.getGender())
                .images(product.getImages())
                .status(product.getStatus())
                .variantCount(count)
                .variants(variantDtos)
                .createdAt(product.getCreatedAt())
                .updatedAt(product.getUpdatedAt())
                .build();
    }

    private ProductVariantDto mapVariantToDto(ProductVariant variant) {
        return ProductVariantDto.builder()
                .id(variant.getId())
                .productId(variant.getProduct().getId())
                .productName(variant.getProduct().getName())
                .articleNumber(variant.getProduct().getArticleNumber())
                .brandName(variant.getProduct().getBrand() != null ? variant.getProduct().getBrand().getName() : null)
                .sizeSystemId(variant.getSizeSystem().getId())
                .sizeSystemCode(variant.getSizeSystem().getCode())
                .sizeId(variant.getSize() != null ? variant.getSize().getId() : null)
                .sizeValue(variant.getSizeValue())
                .color(variant.getColor())
                .sku(variant.getSku())
                .barcode(variant.getBarcode())
                .sellingPrice(variant.getSellingPrice())
                .mrp(variant.getMrp())
                .status(variant.getStatus())
                .createdAt(variant.getCreatedAt())
                .updatedAt(variant.getUpdatedAt())
                .build();
    }
}
