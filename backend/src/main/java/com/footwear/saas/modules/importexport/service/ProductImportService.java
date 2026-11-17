package com.footwear.saas.modules.importexport.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.footwear.saas.modules.catalog.entity.*;
import com.footwear.saas.modules.catalog.repository.*;
import com.footwear.saas.modules.importexport.dto.*;
import com.footwear.saas.modules.importexport.entity.ProductImportDraft;
import com.footwear.saas.modules.importexport.entity.ProductImportHistory;
import com.footwear.saas.modules.importexport.repository.ProductImportDraftRepository;
import com.footwear.saas.modules.importexport.repository.ProductImportHistoryRepository;
import com.footwear.saas.modules.inventory.entity.Inventory;
import com.footwear.saas.modules.inventory.entity.StockMovement;
import com.footwear.saas.modules.inventory.repository.InventoryRepository;
import com.footwear.saas.modules.inventory.repository.StockMovementRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class ProductImportService {

    private static final Logger log = LoggerFactory.getLogger(ProductImportService.class);
    private static final int MAX_DRAFTS_PER_TENANT = 5;
    private static final Duration LOCK_EXPIRY_DURATION = Duration.ofMinutes(15);
    private static final Duration DRAFT_EXPIRY_DURATION = Duration.ofDays(30);
    private static final Duration RECOVERY_DURATION = Duration.ofDays(7);

    private final ProductImportDraftRepository draftRepository;
    private final ProductImportHistoryRepository historyRepository;
    private final ExcelParserService parserService;
    private final ImageProcessorService imageProcessorService;
    private final ProductRepository productRepository;
    private final ProductVariantRepository variantRepository;
    private final BrandRepository brandRepository;
    private final CategoryRepository categoryRepository;
    private final FootwearSizeSystemRepository sizeSystemRepository;
    private final FootwearSizeRepository sizeRepository;
    private final InventoryRepository inventoryRepository;
    private final StockMovementRepository stockMovementRepository;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public ProductImportService(
            ProductImportDraftRepository draftRepository,
            ProductImportHistoryRepository historyRepository,
            ExcelParserService parserService,
            ImageProcessorService imageProcessorService,
            ProductRepository productRepository,
            ProductVariantRepository variantRepository,
            BrandRepository brandRepository,
            CategoryRepository categoryRepository,
            FootwearSizeSystemRepository sizeSystemRepository,
            FootwearSizeRepository sizeRepository,
            InventoryRepository inventoryRepository,
            StockMovementRepository stockMovementRepository,
            ObjectMapper objectMapper,
            Clock clock
    ) {
        this.draftRepository = draftRepository;
        this.historyRepository = historyRepository;
        this.parserService = parserService;
        this.imageProcessorService = imageProcessorService;
        this.productRepository = productRepository;
        this.variantRepository = variantRepository;
        this.brandRepository = brandRepository;
        this.categoryRepository = categoryRepository;
        this.sizeSystemRepository = sizeSystemRepository;
        this.sizeRepository = sizeRepository;
        this.inventoryRepository = inventoryRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    @Transactional
    public ImportDraftDto createDraft(String tenantId, String username, MultipartFile file, MultipartFile imageZip, String draftName) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Excel file is required");
        }

        long activeDraftCount = draftRepository.countByTenantIdAndStatusIn(tenantId, List.of("DRAFT", "VALIDATED"));
        if (activeDraftCount >= MAX_DRAFTS_PER_TENANT) {
            throw new IllegalStateException("Maximum limit of " + MAX_DRAFTS_PER_TENANT + " active drafts reached. Please commit or delete an older draft.");
        }

        ImportValidationResultDto validationResult;
        try (InputStream is = file.getInputStream()) {
            validationResult = parserService.parseAndValidate(is, tenantId);
        } catch (Exception e) {
            throw new RuntimeException("Failed to read Excel file: " + e.getMessage(), e);
        }

        // Process images if zip is provided
        if (imageZip != null && !imageZip.isEmpty()) {
            Map<String, String> imageMap = imageProcessorService.processProductImageZip(imageZip, tenantId);
            if (!imageMap.isEmpty()) {
                for (ExcelProductRowDto prod : validationResult.getProducts()) {
                    if (imageMap.containsKey(prod.getArticleNumber())) {
                        prod.setImageUrl(imageMap.get(prod.getArticleNumber()));
                    }
                }
            }
        }

        String dataJson;
        try {
            dataJson = objectMapper.writeValueAsString(validationResult);
        } catch (Exception e) {
            throw new RuntimeException("Failed to serialize draft data", e);
        }

        Instant now = clock.instant();
        String name = (draftName != null && !draftName.isBlank()) ? draftName.trim() : "Import - " + file.getOriginalFilename();

        ProductImportDraft draft = ProductImportDraft.builder()
                .tenantId(tenantId)
                .draftName(name)
                .fileName(file.getOriginalFilename())
                .fileSizeBytes(file.getSize())
                .dataJson(dataJson)
                .status(validationResult.isValid() ? "VALIDATED" : "DRAFT")
                .currentEditorUsername(username)
                .lockAcquiredAt(now)
                .expiresAt(now.plus(DRAFT_EXPIRY_DURATION))
                .recoveryUntil(now.plus(DRAFT_EXPIRY_DURATION).plus(RECOVERY_DURATION))
                .createdBy(username)
                .build();

        draft = draftRepository.save(draft);

        return mapToDraftDto(draft, validationResult);
    }

    @Transactional(readOnly = true)
    public List<ImportDraftDto> getDrafts(String tenantId) {
        List<ProductImportDraft> drafts = draftRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);
        List<ImportDraftDto> dtos = new ArrayList<>();
        for (ProductImportDraft draft : drafts) {
            ImportValidationResultDto val = deserializeData(draft.getDataJson());
            dtos.add(mapToDraftDto(draft, val));
        }
        return dtos;
    }

    @Transactional(readOnly = true)
    public ImportDraftDto getDraftDetails(String tenantId, Long draftId) {
        ProductImportDraft draft = draftRepository.findByIdAndTenantId(draftId, tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Draft not found"));
        ImportValidationResultDto val = deserializeData(draft.getDataJson());
        return mapToDraftDto(draft, val);
    }

    @Transactional
    public void acquireDraftLock(String tenantId, Long draftId, String username) {
        ProductImportDraft draft = draftRepository.findByIdAndTenantId(draftId, tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Draft not found"));

        Instant now = clock.instant();
        if (draft.getCurrentEditorUsername() != null &&
                !draft.getCurrentEditorUsername().equals(username) &&
                draft.getLockAcquiredAt() != null &&
                draft.getLockAcquiredAt().plus(LOCK_EXPIRY_DURATION).isAfter(now)) {
            throw new IllegalStateException("Draft is currently being edited by user: " + draft.getCurrentEditorUsername());
        }

        draft.setCurrentEditorUsername(username);
        draft.setLockAcquiredAt(now);
        draftRepository.save(draft);
    }

    @Transactional
    public void releaseDraftLock(String tenantId, Long draftId, String username) {
        ProductImportDraft draft = draftRepository.findByIdAndTenantId(draftId, tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Draft not found"));

        if (username.equals(draft.getCurrentEditorUsername())) {
            draft.setCurrentEditorUsername(null);
            draft.setLockAcquiredAt(null);
            draftRepository.save(draft);
        }
    }

    @Transactional
    public void deleteDraft(String tenantId, Long draftId) {
        ProductImportDraft draft = draftRepository.findByIdAndTenantId(draftId, tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Draft not found"));
        draftRepository.delete(draft);
    }

    @Transactional
    public ImportSummaryDto commitImport(String tenantId, String username, ImportCommitRequestDto request) {
        ProductImportDraft draft = draftRepository.findByIdAndTenantId(request.getDraftId(), tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Draft not found"));

        if ("COMMITTED".equals(draft.getStatus())) {
            throw new IllegalStateException("Draft has already been committed");
        }

        ImportValidationResultDto data = deserializeData(draft.getDataJson());
        if (!data.isValid()) {
            throw new IllegalStateException("Cannot commit draft with validation errors. Please resolve errors first.");
        }

        String globalDecision = (request.getDuplicateDecision() != null) ? request.getDuplicateDecision().toUpperCase() : "SKIP";
        Map<String, String> itemDecisions = (request.getItemDecisions() != null) ? request.getItemDecisions() : Collections.emptyMap();

        int newProductsCount = 0;
        int newVariantsCount = 0;
        int updatedProductsCount = 0;
        int skippedCount = 0;
        int failedCount = 0;

        List<String> errorLog = new ArrayList<>();
        Map<String, Product> savedProducts = new HashMap<>();

        // 1. Process Products
        for (ExcelProductRowDto pDto : data.getProducts()) {
            try {
                Optional<Product> existingOpt = productRepository.findByTenantIdAndArticleNumber(tenantId, pDto.getArticleNumber());

                if (existingOpt.isPresent()) {
                    Product prod = existingOpt.get();
                    if ("SKIP".equals(globalDecision)) {
                        savedProducts.put(pDto.getArticleNumber(), prod);
                        skippedCount++;
                        continue;
                    } else if ("UPDATE".equals(globalDecision)) {
                        prod.setName(pDto.getName());
                        if (pDto.getDescription() != null && !pDto.getDescription().isBlank()) {
                            prod.setDescription(pDto.getDescription());
                        }
                        if (pDto.getGender() != null) {
                            prod.setGender(pDto.getGender());
                        }
                        prod = productRepository.save(prod);
                        savedProducts.put(pDto.getArticleNumber(), prod);
                        updatedProductsCount++;
                    } else {
                        savedProducts.put(pDto.getArticleNumber(), prod);
                    }
                } else {
                    Brand brand = getOrCreateBrand(tenantId, pDto.getBrandName());
                    Category category = getOrCreateCategory(tenantId, pDto.getCategoryName());
                    Category subcategory = null;
                    if (pDto.getSubcategoryName() != null && !pDto.getSubcategoryName().isBlank()) {
                        subcategory = getOrCreateSubcategory(tenantId, pDto.getSubcategoryName(), category);
                    }

                    Product newProd = Product.builder()
                            .tenantId(tenantId)
                            .articleNumber(pDto.getArticleNumber())
                            .name(pDto.getName())
                            .brand(brand)
                            .category(category)
                            .subcategory(subcategory)
                            .gender(pDto.getGender() != null ? pDto.getGender() : "UNISEX")
                            .description(pDto.getDescription())
                            .build();

                    newProd = productRepository.save(newProd);
                    savedProducts.put(pDto.getArticleNumber(), newProd);
                    newProductsCount++;
                }
            } catch (Exception e) {
                log.error("Failed to process product row {}", pDto.getArticleNumber(), e);
                failedCount++;
                errorLog.add("Product " + pDto.getArticleNumber() + ": " + e.getMessage());
            }
        }

        // 2. Process Variants
        for (ExcelVariantRowDto vDto : data.getVariants()) {
            try {
                Product parent = savedProducts.get(vDto.getArticleNumber());
                if (parent == null) {
                    failedCount++;
                    errorLog.add("Variant " + vDto.getSku() + ": Parent product " + vDto.getArticleNumber() + " not found or skipped");
                    continue;
                }

                String decision = itemDecisions.getOrDefault(vDto.getSku(), globalDecision);
                Optional<ProductVariant> existingVarOpt = variantRepository.findByTenantIdAndSku(tenantId, vDto.getSku());

                if (existingVarOpt.isPresent()) {
                    ProductVariant var = existingVarOpt.get();
                    if ("SKIP".equals(decision)) {
                        skippedCount++;
                        continue;
                    } else if ("UPDATE".equals(decision)) {
                        // Update selling price and MRP.
                        // STRICT RULE: NEVER touch existing inventory quantity on update!
                        var.setSellingPrice(vDto.getSellingPrice());
                        var.setMrp(vDto.getMrp());
                        if (vDto.getBarcode() != null && !vDto.getBarcode().isBlank()) {
                            var.setBarcode(vDto.getBarcode());
                        }
                        variantRepository.save(var);
                        // Do not modify inventory quantity
                    } else if ("NEW_SKU".equals(decision)) {
                        String uniqueSku = vDto.getSku() + "-" + System.currentTimeMillis() % 10000;
                        createVariantWithOpeningStock(tenantId, parent, vDto, uniqueSku, username);
                        newVariantsCount++;
                    }
                } else {
                    // New variant created
                    createVariantWithOpeningStock(tenantId, parent, vDto, vDto.getSku(), username);
                    newVariantsCount++;
                }
            } catch (Exception e) {
                log.error("Failed to process variant row {}", vDto.getSku(), e);
                failedCount++;
                errorLog.add("Variant " + vDto.getSku() + ": " + e.getMessage());
            }
        }

        // 3. Record Import History (Non-deletable)
        String importNo = "IMP-" + System.currentTimeMillis();
        String errorJson = null;
        try {
            if (!errorLog.isEmpty()) {
                errorJson = objectMapper.writeValueAsString(errorLog);
            }
        } catch (Exception ignored) {}

        String importStatus = (failedCount == 0) ? "SUCCESS" : (newVariantsCount > 0 || updatedProductsCount > 0 ? "PARTIAL_SUCCESS" : "FAILED");

        ProductImportHistory history = ProductImportHistory.builder()
                .tenantId(tenantId)
                .importNumber(importNo)
                .fileName(draft.getFileName())
                .importedBy(username)
                .totalProducts(data.getTotalProducts())
                .totalVariants(data.getTotalVariants())
                .newProducts(newProductsCount)
                .newVariants(newVariantsCount)
                .updatedProducts(updatedProductsCount)
                .skippedRecords(skippedCount)
                .failedRecords(failedCount)
                .errorDetailsJson(errorJson)
                .status(importStatus)
                .build();

        history = historyRepository.save(history);

        // Mark draft as committed
        draft.setStatus("COMMITTED");
        draftRepository.save(draft);

        return ImportSummaryDto.builder()
                .id(history.getId())
                .importNumber(history.getImportNumber())
                .fileName(history.getFileName())
                .importedBy(history.getImportedBy())
                .status(history.getStatus())
                .totalProducts(history.getTotalProducts())
                .totalVariants(history.getTotalVariants())
                .newProducts(history.getNewProducts())
                .newVariants(history.getNewVariants())
                .updatedProducts(history.getUpdatedProducts())
                .skippedRecords(history.getSkippedRecords())
                .failedRecords(history.getFailedRecords())
                .errorDetailsJson(history.getErrorDetailsJson())
                .createdAt(history.getCreatedAt())
                .build();
    }

    private void createVariantWithOpeningStock(String tenantId, Product product, ExcelVariantRowDto vDto, String sku, String username) {
        FootwearSizeSystem sizeSystem = getOrCreateSizeSystem(tenantId, vDto.getSizeSystemName());
        FootwearSize size = getOrCreateFootwearSize(tenantId, sizeSystem, vDto.getSizeValue());

        ProductVariant variant = ProductVariant.builder()
                .tenantId(tenantId)
                .product(product)
                .sizeSystem(sizeSystem)
                .size(size)
                .sizeValue(vDto.getSizeValue())
                .color(vDto.getColor())
                .sku(sku)
                .barcode(vDto.getBarcode())
                .sellingPrice(vDto.getSellingPrice())
                .mrp(vDto.getMrp())
                .status("ACTIVE")
                .build();

        variant = variantRepository.save(variant);

        // Initial opening stock only for newly created items
        int openingStock = (vDto.getOpeningStock() != null && vDto.getOpeningStock() > 0) ? vDto.getOpeningStock() : 0;
        Inventory inventory = Inventory.builder()
                .tenantId(tenantId)
                .variant(variant)
                .quantity(openingStock)
                .lowStockThreshold(5)
                .build();
        inventoryRepository.save(inventory);

        if (openingStock > 0) {
            StockMovement movement = StockMovement.builder()
                    .tenantId(tenantId)
                    .variant(variant)
                    .movementType("OPENING_STOCK")
                    .quantity(openingStock)
                    .balanceBefore(0)
                    .balanceAfter(openingStock)
                    .reason("Initial Opening Stock from Excel Import")
                    .referenceNumber(sku)
                    .performedBy(username)
                    .build();
            stockMovementRepository.save(movement);
        }
    }

    private Brand getOrCreateBrand(String tenantId, String brandName) {
        return brandRepository.findByTenantIdAndNameIgnoreCase(tenantId, brandName)
                .orElseGet(() -> {
                    Brand b = Brand.builder()
                            .tenantId(tenantId)
                            .name(brandName)
                            .isActive(true)
                            .build();
                    return brandRepository.save(b);
                });
    }

    private Category getOrCreateCategory(String tenantId, String categoryName) {
        return categoryRepository.findByTenantIdAndNameIgnoreCaseAndParentIsNull(tenantId, categoryName)
                .orElseGet(() -> {
                    Category c = Category.builder()
                            .tenantId(tenantId)
                            .name(categoryName)
                            .isActive(true)
                            .build();
                    return categoryRepository.save(c);
                });
    }

    private Category getOrCreateSubcategory(String tenantId, String subcategoryName, Category parent) {
        return categoryRepository.findByTenantIdAndNameIgnoreCaseAndParent(tenantId, subcategoryName, parent)
                .orElseGet(() -> {
                    Category sc = Category.builder()
                            .tenantId(tenantId)
                            .name(subcategoryName)
                            .parent(parent)
                            .isActive(true)
                            .build();
                    return categoryRepository.save(sc);
                });
    }

    private FootwearSizeSystem getOrCreateSizeSystem(String tenantId, String code) {
        String sysCode = (code != null && !code.isBlank()) ? code.toUpperCase().trim() : "IND";
        return sizeSystemRepository.findByCodeIgnoreCase(sysCode)
                .orElseGet(() -> {
                    FootwearSizeSystem sys = FootwearSizeSystem.builder()
                            .code(sysCode)
                            .name(sysCode + " Size Standard")
                            .region("India")
                            .description(sysCode + " Standard")
                            .build();
                    return sizeSystemRepository.save(sys);
                });
    }

    private FootwearSize getOrCreateFootwearSize(String tenantId, FootwearSizeSystem sizeSystem, String sizeValue) {
        return sizeRepository.findBySystemIdAndSizeValueIgnoreCase(sizeSystem.getId(), sizeValue)
                .orElseGet(() -> {
                    FootwearSize s = FootwearSize.builder()
                            .system(sizeSystem)
                            .sizeValue(sizeValue)
                            .sortOrder(1)
                            .gender("UNISEX")
                            .build();
                    return sizeRepository.save(s);
                });
    }

    @Transactional(readOnly = true)
    public List<ProductImportHistory> getImportHistories(String tenantId) {
        return historyRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);
    }

    private ImportValidationResultDto deserializeData(String json) {
        try {
            return objectMapper.readValue(json, ImportValidationResultDto.class);
        } catch (Exception e) {
            return new ImportValidationResultDto();
        }
    }

    private ImportDraftDto mapToDraftDto(ProductImportDraft draft, ImportValidationResultDto val) {
        Instant now = clock.instant();
        boolean locked = draft.getCurrentEditorUsername() != null &&
                draft.getLockAcquiredAt() != null &&
                draft.getLockAcquiredAt().plus(LOCK_EXPIRY_DURATION).isAfter(now);

        return ImportDraftDto.builder()
                .id(draft.getId())
                .draftName(draft.getDraftName())
                .fileName(draft.getFileName())
                .fileSizeBytes(draft.getFileSizeBytes())
                .status(draft.getStatus())
                .currentEditorUsername(draft.getCurrentEditorUsername())
                .lockAcquiredAt(draft.getLockAcquiredAt())
                .expiresAt(draft.getExpiresAt())
                .recoveryUntil(draft.getRecoveryUntil())
                .createdBy(draft.getCreatedBy())
                .createdAt(draft.getCreatedAt())
                .totalProducts(val.getTotalProducts())
                .totalVariants(val.getTotalVariants())
                .locked(locked)
                .dataJson(draft.getDataJson())
                .build();
    }
}
