package com.footwear.saas.modules.backup.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.backup.dto.BackupEntitlementDto;
import com.footwear.saas.modules.backup.dto.BackupRestoreRequestDto;
import com.footwear.saas.modules.backup.entity.BackupRecord;
import com.footwear.saas.modules.backup.entity.BackupRestoreLog;
import com.footwear.saas.modules.backup.repository.BackupRecordRepository;
import com.footwear.saas.modules.backup.repository.BackupRestoreLogRepository;
import com.footwear.saas.modules.billing.entity.BillCustomization;
import com.footwear.saas.modules.billing.repository.BillCustomizationRepository;
import com.footwear.saas.modules.catalog.entity.Brand;
import com.footwear.saas.modules.catalog.entity.Category;
import com.footwear.saas.modules.catalog.entity.Product;
import com.footwear.saas.modules.catalog.entity.ProductVariant;
import com.footwear.saas.modules.catalog.repository.*;
import com.footwear.saas.modules.gst.entity.*;
import com.footwear.saas.modules.gst.repository.*;
import com.footwear.saas.modules.inventory.entity.Inventory;
import com.footwear.saas.modules.inventory.entity.StockMovement;
import com.footwear.saas.modules.inventory.repository.InventoryRepository;
import com.footwear.saas.modules.inventory.repository.StockMovementRepository;
import com.footwear.saas.modules.pos.entity.Sale;
import com.footwear.saas.modules.pos.entity.SaleItem;
import com.footwear.saas.modules.pos.entity.SalePayment;
import com.footwear.saas.modules.pos.repository.SaleItemRepository;
import com.footwear.saas.modules.pos.repository.SalePaymentRepository;
import com.footwear.saas.modules.pos.repository.SaleRepository;
import com.footwear.saas.modules.returns.entity.ExchangeItem;
import com.footwear.saas.modules.returns.entity.ProductReturn;
import com.footwear.saas.modules.returns.entity.ReturnItem;
import com.footwear.saas.modules.returns.repository.ExchangeItemRepository;
import com.footwear.saas.modules.returns.repository.ProductReturnRepository;
import com.footwear.saas.modules.returns.repository.ReturnItemRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.*;

@Service
public class BackupRestoreService {

    private static final Logger log = LoggerFactory.getLogger(BackupRestoreService.class);

    private final BackupRecordRepository backupRecordRepository;
    private final BackupRestoreLogRepository restoreLogRepository;
    private final BackupEntitlementService entitlementService;
    private final BackupEncryptionService encryptionService;
    private final BackupStorageService storageService;
    private final ProductRepository productRepository;
    private final ProductVariantRepository variantRepository;
    private final BrandRepository brandRepository;
    private final CategoryRepository categoryRepository;
    private final FootwearSizeRepository sizeRepository;
    private final InventoryRepository inventoryRepository;
    private final StockMovementRepository stockMovementRepository;
    private final SaleRepository saleRepository;
    private final SaleItemRepository saleItemRepository;
    private final SalePaymentRepository salePaymentRepository;
    private final ProductReturnRepository returnRepository;
    private final ReturnItemRepository returnItemRepository;
    private final ExchangeItemRepository exchangeItemRepository;
    private final BillCustomizationRepository billCustomizationRepository;
    private final ShopGstSettingRepository shopGstSettingRepository;
    private final GstInvoiceRepository gstInvoiceRepository;
    private final GstInvoiceItemRepository gstInvoiceItemRepository;
    private final GstCreditDebitNoteRepository gstCreditDebitNoteRepository;
    private final GstCreditDebitNoteItemRepository gstCreditDebitNoteItemRepository;
    private final PurchaseGstEntryRepository purchaseGstEntryRepository;
    private final PurchaseGstItemRepository purchaseGstItemRepository;
    private final GstRateRepository gstRateRepository;
    private final GstCategorySettingRepository gstCategorySettingRepository;
    private final GstProductSettingRepository gstProductSettingRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.footwear.saas.modules.locations.service.LocationService locationService;

    public BackupRestoreService(
            BackupRecordRepository backupRecordRepository,
            BackupRestoreLogRepository restoreLogRepository,
            BackupEntitlementService entitlementService,
            BackupEncryptionService encryptionService,
            BackupStorageService storageService,
            ProductRepository productRepository,
            ProductVariantRepository variantRepository,
            BrandRepository brandRepository,
            CategoryRepository categoryRepository,
            FootwearSizeRepository sizeRepository,
            InventoryRepository inventoryRepository,
            StockMovementRepository stockMovementRepository,
            SaleRepository saleRepository,
            SaleItemRepository saleItemRepository,
            SalePaymentRepository salePaymentRepository,
            ProductReturnRepository returnRepository,
            ReturnItemRepository returnItemRepository,
            ExchangeItemRepository exchangeItemRepository,
            BillCustomizationRepository billCustomizationRepository,
            ShopGstSettingRepository shopGstSettingRepository,
            GstInvoiceRepository gstInvoiceRepository,
            GstInvoiceItemRepository gstInvoiceItemRepository,
            GstCreditDebitNoteRepository gstCreditDebitNoteRepository,
            GstCreditDebitNoteItemRepository gstCreditDebitNoteItemRepository,
            PurchaseGstEntryRepository purchaseGstEntryRepository,
            PurchaseGstItemRepository purchaseGstItemRepository,
            GstRateRepository gstRateRepository,
            GstCategorySettingRepository gstCategorySettingRepository,
            GstProductSettingRepository gstProductSettingRepository,
            UserRepository userRepository,
            ObjectMapper objectMapper,
            Clock clock) {
        this.backupRecordRepository = backupRecordRepository;
        this.restoreLogRepository = restoreLogRepository;
        this.entitlementService = entitlementService;
        this.encryptionService = encryptionService;
        this.storageService = storageService;
        this.productRepository = productRepository;
        this.variantRepository = variantRepository;
        this.brandRepository = brandRepository;
        this.categoryRepository = categoryRepository;
        this.sizeRepository = sizeRepository;
        this.inventoryRepository = inventoryRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.saleRepository = saleRepository;
        this.saleItemRepository = saleItemRepository;
        this.salePaymentRepository = salePaymentRepository;
        this.returnRepository = returnRepository;
        this.returnItemRepository = returnItemRepository;
        this.exchangeItemRepository = exchangeItemRepository;
        this.billCustomizationRepository = billCustomizationRepository;
        this.shopGstSettingRepository = shopGstSettingRepository;
        this.gstInvoiceRepository = gstInvoiceRepository;
        this.gstInvoiceItemRepository = gstInvoiceItemRepository;
        this.gstCreditDebitNoteRepository = gstCreditDebitNoteRepository;
        this.gstCreditDebitNoteItemRepository = gstCreditDebitNoteItemRepository;
        this.purchaseGstEntryRepository = purchaseGstEntryRepository;
        this.purchaseGstItemRepository = purchaseGstItemRepository;
        this.gstRateRepository = gstRateRepository;
        this.gstCategorySettingRepository = gstCategorySettingRepository;
        this.gstProductSettingRepository = gstProductSettingRepository;
        this.userRepository = userRepository;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    @Transactional
    public BackupRestoreLog executeRestore(String tenantId, String username, BackupRestoreRequestDto request) {
        // Enforce Selective Restore Only
        if (request.getSelectedCategories() == null || request.getSelectedCategories().isEmpty()) {
            throw new IllegalArgumentException(
                    "Full database restore is prohibited. Please select specific categories to restore.");
        }

        BackupEntitlementDto entitlement = entitlementService.getEntitlement(tenantId);
        if (!entitlement.isCanRestore()) {
            throw new IllegalStateException("Tenant is not entitled to restore backups. Active subscription required.");
        }

        BackupRecord backupRecord = backupRecordRepository.findByIdAndTenantId(request.getBackupId(), tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Backup record not found"));

        String catJson;
        try {
            catJson = objectMapper.writeValueAsString(request.getSelectedCategories());
        } catch (Exception e) {
            catJson = "[]";
        }

        BackupRestoreLog restoreLog = BackupRestoreLog.builder()
                .tenantId(tenantId)
                .backup(backupRecord)
                .restoreMode(request.getRestoreMode().toUpperCase())
                .selectedCategories(catJson)
                .status("PROCESSING")
                .progressPercent(10)
                .recordsRestored(0)
                .isTestRestore(request.isTestRestore())
                .initiatedBy(username)
                .build();
        restoreLog = restoreLogRepository.save(restoreLog);

        try {
            // 1. Retrieve & verify checksum
            byte[] encryptedBytes = storageService.retrieveBackup(tenantId, backupRecord.getGoogleDriveFileId(),
                    backupRecord.getFileName());
            String checksum = encryptionService.computeSha256Checksum(encryptedBytes);
            if (!checksum.equalsIgnoreCase(backupRecord.getChecksumSha256())) {
                throw new IllegalStateException("Corrupt backup file: Checksum does not match stored signature");
            }

            // 2. Decrypt
            restoreLog.setProgressPercent(30);
            byte[] decryptedBytes = encryptionService.decrypt(encryptedBytes);
            String jsonContent = new String(decryptedBytes, StandardCharsets.UTF_8);
            Map<String, Object> data = objectMapper.readValue(jsonContent, Map.class);

            restoreLog.setProgressPercent(50);

            // 3. If Test Restore: perform validation only, do not write to DB
            if (request.isTestRestore()) {
                backupRecord.setIsTestRestorePassed(true);
                backupRecordRepository.save(backupRecord);

                restoreLog.setStatus("COMPLETED");
                restoreLog.setProgressPercent(100);
                restoreLog.setRecordsRestored(0);
                restoreLog.setCompletedAt(clock.instant());
                return restoreLogRepository.save(restoreLog);
            }

            // 4. Actual selective restore of entities in proper dependency order
            int restoredCount = 0;
            List<String> selectedCategories = request.getSelectedCategories();

            // Identity Maps to preserve referential integrity across restored records
            Map<Long, Brand> brandMap = new HashMap<>();
            Map<Long, Category> categoryMap = new HashMap<>();
            Map<Long, Product> productMap = new HashMap<>();
            Map<Long, ProductVariant> variantMap = new HashMap<>();
            Map<Long, Sale> saleMap = new HashMap<>();
            Map<Long, SaleItem> saleItemMap = new HashMap<>();
            Map<Long, ProductReturn> returnMap = new HashMap<>();
            Map<Long, GstInvoice> gstInvoiceMap = new HashMap<>();
            Map<Long, PurchaseGstEntry> purchaseEntryMap = new HashMap<>();

            // STEP 4.1: SETTINGS (Bill Customization & Shop GST Settings)
            if (selectedCategories.contains("SETTINGS") && data.containsKey("SETTINGS")) {
                Map<String, Object> settings = (Map<String, Object>) data.get("SETTINGS");
                if (settings != null) {
                    if (settings.containsKey("billCustomizations") && settings.get("billCustomizations") != null) {
                        BillCustomization incoming = objectMapper.convertValue(settings.get("billCustomizations"),
                                BillCustomization.class);
                        BillCustomization existing = billCustomizationRepository.findByTenantId(tenantId).orElse(null);
                        if (existing != null) {
                            existing.setTemplateName(incoming.getTemplateName());
                            existing.setLogoUrl(incoming.getLogoUrl());
                            existing.setLogoPosition(incoming.getLogoPosition());
                            existing.setLogoSize(incoming.getLogoSize());
                            existing.setPrimaryColor(incoming.getPrimaryColor());
                            existing.setFontStyle(incoming.getFontStyle());
                            existing.setFontSize(incoming.getFontSize());
                            existing.setTextAlignment(incoming.getTextAlignment());
                            existing.setHeaderMessage(incoming.getHeaderMessage());
                            existing.setFooterMessage(incoming.getFooterMessage());
                            existing.setThankYouMessage(incoming.getThankYouMessage());
                            existing.setReturnPolicyText(incoming.getReturnPolicyText());
                            existing.setShowBrand(incoming.getShowBrand());
                            existing.setShowArticleNumber(incoming.getShowArticleNumber());
                            existing.setShowSku(incoming.getShowSku());
                            existing.setShowSize(incoming.getShowSize());
                            existing.setShowColor(incoming.getShowColor());
                            existing.setShowCustomerDetails(incoming.getShowCustomerDetails());
                            existing.setShowTaxBreakdown(incoming.getShowTaxBreakdown());
                            existing.setShowMrp(incoming.getShowMrp());
                            existing.setShowDiscount(incoming.getShowDiscount());
                            existing.setShowReturnPolicy(incoming.getShowReturnPolicy());
                            existing.setQrPosition(incoming.getQrPosition());
                            existing.setQrSize(incoming.getQrSize());
                            existing.setQrCustomText(incoming.getQrCustomText());
                            existing.setDefaultPaperSize(incoming.getDefaultPaperSize());
                            billCustomizationRepository.save(existing);
                        } else {
                            incoming.setId(null);
                            incoming.setTenantId(tenantId);
                            billCustomizationRepository.save(incoming);
                        }
                        restoredCount++;
                    }

                    if (settings.containsKey("gstSettings") && settings.get("gstSettings") != null) {
                        ShopGstSetting incomingGst = objectMapper.convertValue(settings.get("gstSettings"),
                                ShopGstSetting.class);
                        ShopGstSetting existingGst = shopGstSettingRepository.findByTenantId(tenantId).orElse(null);
                        if (existingGst != null) {
                            existingGst.setRegistrationType(incomingGst.getRegistrationType());
                            existingGst.setGstin(incomingGst.getGstin());
                            existingGst.setLegalBusinessName(incomingGst.getLegalBusinessName());
                            existingGst.setTradeName(incomingGst.getTradeName());
                            existingGst.setStateCode(incomingGst.getStateCode());
                            existingGst.setStateName(incomingGst.getStateName());
                            existingGst.setTaxCalculationMode(incomingGst.getTaxCalculationMode());
                            shopGstSettingRepository.save(existingGst);
                        } else {
                            incomingGst.setId(null);
                            incomingGst.setTenantId(tenantId);
                            shopGstSettingRepository.save(incomingGst);
                        }
                        restoredCount++;
                    }
                }
            }

            // STEP 4.2: CATALOG (Brands, Categories, Products, Variants)
            if (selectedCategories.contains("CATALOG") && data.containsKey("CATALOG")) {
                Map<String, Object> catalog = (Map<String, Object>) data.get("CATALOG");
                if (catalog != null) {
                    // 1. Brands
                    List<?> brandsRaw = (List<?>) catalog.get("brands");
                    if (brandsRaw != null) {
                        for (Object obj : brandsRaw) {
                            Brand b = objectMapper.convertValue(obj, Brand.class);
                            Long oldId = b.getId();
                            Brand existing = brandRepository.findByTenantIdAndNameIgnoreCase(tenantId, b.getName())
                                    .orElse(null);
                            if (existing != null) {
                                brandMap.put(oldId, existing);
                            } else {
                                b.setId(null);
                                b.setTenantId(tenantId);
                                Brand saved = brandRepository.save(b);
                                brandMap.put(oldId, saved);
                                restoredCount++;
                            }
                        }
                    }

                    // 2. Categories
                    List<?> categoriesRaw = (List<?>) catalog.get("categories");
                    if (categoriesRaw != null) {
                        for (Object obj : categoriesRaw) {
                            Category c = objectMapper.convertValue(obj, Category.class);
                            Long oldId = c.getId();
                            Category existing = categoryRepository
                                    .findByTenantIdAndNameIgnoreCaseAndParentIsNull(tenantId, c.getName()).orElse(null);
                            if (existing != null) {
                                categoryMap.put(oldId, existing);
                            } else {
                                c.setId(null);
                                c.setTenantId(tenantId);
                                Category saved = categoryRepository.save(c);
                                categoryMap.put(oldId, saved);
                                restoredCount++;
                            }
                        }
                    }

                    // 3. Products
                    List<?> productsRaw = (List<?>) catalog.get("products");
                    if (productsRaw != null) {
                        for (Object obj : productsRaw) {
                            Product p = objectMapper.convertValue(obj, Product.class);
                            Long oldId = p.getId();
                            Product existing = productRepository
                                    .findByTenantIdAndArticleNumber(tenantId, p.getArticleNumber()).orElse(null);
                            if (existing != null) {
                                productMap.put(oldId, existing);
                            } else {
                                p.setId(null);
                                p.setTenantId(tenantId);
                                if (p.getBrand() != null && brandMap.containsKey(p.getBrand().getId())) {
                                    p.setBrand(brandMap.get(p.getBrand().getId()));
                                } else if (p.getBrand() != null && p.getBrand().getName() != null) {
                                    brandRepository.findByTenantIdAndNameIgnoreCase(tenantId, p.getBrand().getName())
                                            .ifPresent(p::setBrand);
                                }
                                if (p.getCategory() != null && categoryMap.containsKey(p.getCategory().getId())) {
                                    p.setCategory(categoryMap.get(p.getCategory().getId()));
                                } else if (p.getCategory() != null && p.getCategory().getName() != null) {
                                    categoryRepository.findByTenantIdAndNameIgnoreCaseAndParentIsNull(tenantId,
                                            p.getCategory().getName()).ifPresent(p::setCategory);
                                }
                                Product saved = productRepository.save(p);
                                productMap.put(oldId, saved);
                                restoredCount++;
                            }
                        }
                    }

                    // 4. Product Variants
                    List<?> variantsRaw = (List<?>) catalog.get("variants");
                    if (variantsRaw != null) {
                        for (Object obj : variantsRaw) {
                            ProductVariant pv = objectMapper.convertValue(obj, ProductVariant.class);
                            Long oldId = pv.getId();
                            ProductVariant existing = variantRepository
                                    .findByTenantIdAndSkuIgnoreCase(tenantId, pv.getSku()).orElse(null);
                            if (existing != null) {
                                variantMap.put(oldId, existing);
                            } else {
                                pv.setId(null);
                                pv.setTenantId(tenantId);
                                if (pv.getProduct() != null && productMap.containsKey(pv.getProduct().getId())) {
                                    pv.setProduct(productMap.get(pv.getProduct().getId()));
                                } else if (pv.getProduct() != null && pv.getProduct().getArticleNumber() != null) {
                                    productRepository.findByTenantIdAndArticleNumber(tenantId,
                                            pv.getProduct().getArticleNumber()).ifPresent(pv::setProduct);
                                }
                                ProductVariant saved = variantRepository.save(pv);
                                variantMap.put(oldId, saved);
                                restoredCount++;
                            }
                        }
                    }
                }
            }

            // STEP 4.3: INVENTORY (Inventory & Stock Movements)
            if (selectedCategories.contains("INVENTORY") && data.containsKey("INVENTORY")) {
                Map<String, Object> invMap = (Map<String, Object>) data.get("INVENTORY");
                if (invMap != null) {
                    Long targetLocationId = locationService != null ? locationService.resolveLocationId(tenantId, null) : null;
                    List<?> invRaw = (List<?>) invMap.get("inventory");
                    if (invRaw != null) {
                        for (Object obj : invRaw) {
                            Inventory inv = objectMapper.convertValue(obj, Inventory.class);
                            ProductVariant resolvedVariant = null;
                            if (inv.getVariant() != null) {
                                resolvedVariant = variantMap.get(inv.getVariant().getId());
                                if (resolvedVariant == null && inv.getVariant().getSku() != null) {
                                    resolvedVariant = variantRepository
                                            .findByTenantIdAndSkuIgnoreCase(tenantId, inv.getVariant().getSku())
                                            .orElse(null);
                                }
                            }
                            if (resolvedVariant != null) {
                                Long effectiveLocationId = targetLocationId != null ? targetLocationId : inv.getLocationId();
                                Optional<Inventory> existing = effectiveLocationId != null
                                        ? inventoryRepository.findByTenantIdAndLocationIdAndVariantId(
                                                tenantId, effectiveLocationId, resolvedVariant.getId())
                                        : inventoryRepository.findByTenantIdAndVariantId(tenantId, resolvedVariant.getId());
                                if (existing.isPresent()) {
                                    Inventory current = existing.get();
                                    current.setQuantity(inv.getQuantity());
                                    current.setLowStockThreshold(inv.getLowStockThreshold());
                                    inventoryRepository.save(current);
                                } else {
                                    inv.setId(null);
                                    inv.setTenantId(tenantId);
                                    if (effectiveLocationId != null) {
                                        inv.setLocationId(effectiveLocationId);
                                    }
                                    inv.setVariant(resolvedVariant);
                                    inventoryRepository.save(inv);
                                    restoredCount++;
                                }
                            }
                        }
                    }

                    List<?> movesRaw = (List<?>) invMap.get("movements");
                    if (movesRaw != null) {
                        for (Object obj : movesRaw) {
                            StockMovement mv = objectMapper.convertValue(obj, StockMovement.class);
                            ProductVariant resolvedVariant = null;
                            if (mv.getVariant() != null) {
                                resolvedVariant = variantMap.get(mv.getVariant().getId());
                                if (resolvedVariant == null && mv.getVariant().getSku() != null) {
                                    resolvedVariant = variantRepository
                                            .findByTenantIdAndSkuIgnoreCase(tenantId, mv.getVariant().getSku())
                                            .orElse(null);
                                }
                            }
                            if (resolvedVariant != null) {
                                mv.setId(null);
                                mv.setTenantId(tenantId);
                                if (targetLocationId != null) {
                                    mv.setLocationId(targetLocationId);
                                }
                                mv.setVariant(resolvedVariant);
                                stockMovementRepository.save(mv);
                                restoredCount++;
                            }
                        }
                    }
                }
            }

            // STEP 4.4: SALES (Sales, Items, Payments)
            if (selectedCategories.contains("SALES") && data.containsKey("SALES")) {
                Map<String, Object> salesMap = (Map<String, Object>) data.get("SALES");
                if (salesMap != null) {
                    Long targetLocationId = locationService != null ? locationService.resolveLocationId(tenantId, null) : null;
                    List<?> salesRaw = (List<?>) salesMap.get("sales");
                    if (salesRaw != null) {
                        for (Object obj : salesRaw) {
                            Sale s = objectMapper.convertValue(obj, Sale.class);
                            Long oldId = s.getId();
                            Sale existing = saleRepository.findByTenantIdAndSaleNumber(tenantId, s.getSaleNumber())
                                    .orElse(null);
                            if (existing != null) {
                                saleMap.put(oldId, existing);
                            } else {
                                s.setId(null);
                                s.setTenantId(tenantId);
                                if (targetLocationId != null) {
                                    s.setLocationId(targetLocationId);
                                }
                                if (s.getSalesperson() != null && s.getSalesperson().getId() != null) {
                                    userRepository.findById(s.getSalesperson().getId()).ifPresent(s::setSalesperson);
                                }
                                if (s.getSalesperson() == null) {
                                    userRepository.findByTenantIdAndUsername(tenantId, username)
                                            .ifPresent(s::setSalesperson);
                                }
                                if (s.getPublicAccessToken() == null || saleRepository.findByPublicAccessToken(s.getPublicAccessToken()).isPresent()) {
                                    s.setPublicAccessToken(UUID.randomUUID().toString().replace("-", ""));
                                }
                                Sale saved = saleRepository.save(s);
                                saleMap.put(oldId, saved);
                                restoredCount++;
                            }
                        }
                    }

                    List<?> itemsRaw = (List<?>) salesMap.get("items");
                    if (itemsRaw != null) {
                        for (Object obj : itemsRaw) {
                            SaleItem item = objectMapper.convertValue(obj, SaleItem.class);
                            Long oldId = item.getId();
                            Sale parentSale = null;
                            if (item.getSale() != null) {
                                parentSale = saleMap.get(item.getSale().getId());
                            }
                            if (parentSale != null) {
                                item.setId(null);
                                item.setTenantId(tenantId);
                                item.setSale(parentSale);
                                if (item.getVariant() != null) {
                                    ProductVariant resolved = variantMap.get(item.getVariant().getId());
                                    if (resolved == null && item.getVariant().getSku() != null) {
                                        resolved = variantRepository
                                                .findByTenantIdAndSkuIgnoreCase(tenantId, item.getVariant().getSku())
                                                .orElse(null);
                                    }
                                    if (resolved != null) {
                                        item.setVariant(resolved);
                                    }
                                }
                                SaleItem saved = saleItemRepository.save(item);
                                saleItemMap.put(oldId, saved);
                                restoredCount++;
                            }
                        }
                    }

                    List<?> paymentsRaw = (List<?>) salesMap.get("payments");
                    if (paymentsRaw != null) {
                        for (Object obj : paymentsRaw) {
                            SalePayment p = objectMapper.convertValue(obj, SalePayment.class);
                            Sale parentSale = null;
                            if (p.getSale() != null) {
                                parentSale = saleMap.get(p.getSale().getId());
                            }
                            if (parentSale != null) {
                                p.setId(null);
                                p.setTenantId(tenantId);
                                p.setSale(parentSale);
                                salePaymentRepository.save(p);
                                restoredCount++;
                            }
                        }
                    }
                }
            }

            // STEP 4.5: RETURNS (Returns, Items, Exchanges)
            if (selectedCategories.contains("RETURNS") && data.containsKey("RETURNS")) {
                Map<String, Object> returnsMap = (Map<String, Object>) data.get("RETURNS");
                if (returnsMap != null) {
                    List<?> retRaw = (List<?>) returnsMap.get("returns");
                    if (retRaw != null) {
                        for (Object obj : retRaw) {
                            ProductReturn ret = objectMapper.convertValue(obj, ProductReturn.class);
                            Long oldId = ret.getId();
                            ProductReturn existing = returnRepository
                                    .findByTenantIdAndReturnNumber(tenantId, ret.getReturnNumber()).orElse(null);
                            if (existing != null) {
                                returnMap.put(oldId, existing);
                            } else {
                                ret.setId(null);
                                ret.setTenantId(tenantId);
                                if (ret.getSale() != null) {
                                    Sale orig = saleMap.get(ret.getSale().getId());
                                    if (orig == null && ret.getSale().getSaleNumber() != null) {
                                        orig = saleRepository.findByTenantIdAndSaleNumber(tenantId,
                                                ret.getSale().getSaleNumber()).orElse(null);
                                    }
                                    if (orig != null) {
                                        ret.setSale(orig);
                                    }
                                }
                                ProductReturn saved = returnRepository.save(ret);
                                returnMap.put(oldId, saved);
                                restoredCount++;
                            }
                        }
                    }

                    List<?> itemsRaw = (List<?>) returnsMap.get("items");
                    if (itemsRaw != null) {
                        for (Object obj : itemsRaw) {
                            ReturnItem item = objectMapper.convertValue(obj, ReturnItem.class);
                            ProductReturn parentRet = null;
                            if (item.getProductReturn() != null) {
                                parentRet = returnMap.get(item.getProductReturn().getId());
                            }
                            if (parentRet != null) {
                                item.setId(null);
                                item.setTenantId(tenantId);
                                item.setProductReturn(parentRet);
                                if (item.getReturnedVariant() != null) {
                                    ProductVariant resolved = variantMap.get(item.getReturnedVariant().getId());
                                    if (resolved == null && item.getReturnedVariant().getSku() != null) {
                                        resolved = variantRepository
                                                .findByTenantIdAndSkuIgnoreCase(tenantId, item.getReturnedVariant().getSku())
                                                .orElse(null);
                                    }
                                    if (resolved != null) {
                                        item.setReturnedVariant(resolved);
                                    }
                                }
                                returnItemRepository.save(item);
                                restoredCount++;
                            }
                        }
                    }

                    List<?> exchRaw = (List<?>) returnsMap.get("exchanges");
                    if (exchRaw != null) {
                        for (Object obj : exchRaw) {
                            ExchangeItem ex = objectMapper.convertValue(obj, ExchangeItem.class);
                            ProductReturn parentRet = null;
                            if (ex.getProductReturn() != null) {
                                parentRet = returnMap.get(ex.getProductReturn().getId());
                            }
                            if (parentRet != null) {
                                ex.setId(null);
                                ex.setTenantId(tenantId);
                                ex.setProductReturn(parentRet);
                                if (ex.getReplacementVariant() != null) {
                                    ProductVariant resolved = variantMap.get(ex.getReplacementVariant().getId());
                                    if (resolved == null && ex.getReplacementVariant().getSku() != null) {
                                        resolved = variantRepository
                                                .findByTenantIdAndSkuIgnoreCase(tenantId, ex.getReplacementVariant().getSku())
                                                .orElse(null);
                                    }
                                    if (resolved != null) {
                                        ex.setReplacementVariant(resolved);
                                    }
                                }
                                exchangeItemRepository.save(ex);
                                restoredCount++;
                            }
                        }
                    }
                }
            }

            // STEP 4.6: GST (Rates, Category/Product Settings, Invoices, Notes, Purchases)
            if (selectedCategories.contains("GST") && data.containsKey("GST")) {
                Map<String, Object> gstMap = (Map<String, Object>) data.get("GST");
                if (gstMap != null) {
                    // 1. GST Rates
                    List<?> ratesRaw = (List<?>) gstMap.get("rates");
                    if (ratesRaw != null) {
                        for (Object obj : ratesRaw) {
                            GstRate r = objectMapper.convertValue(obj, GstRate.class);
                            if (r.getRatePercentage() != null) {
                                Optional<GstRate> existing = gstRateRepository
                                        .findByRatePercentageAndTenantId(r.getRatePercentage(), tenantId);
                                if (existing.isEmpty()) {
                                    r.setId(null);
                                    r.setTenantId(tenantId);
                                    gstRateRepository.save(r);
                                    restoredCount++;
                                }
                            }
                        }
                    }

                    // 2. GST Invoices
                    List<?> invoicesRaw = (List<?>) gstMap.get("invoices");
                    if (invoicesRaw != null) {
                        for (Object obj : invoicesRaw) {
                            GstInvoice inv = objectMapper.convertValue(obj, GstInvoice.class);
                            Long oldId = inv.getId();
                            GstInvoice existing = gstInvoiceRepository
                                    .findByTenantIdAndInvoiceNumber(tenantId, inv.getInvoiceNumber()).orElse(null);
                            if (existing != null) {
                                gstInvoiceMap.put(oldId, existing);
                            } else {
                                inv.setId(null);
                                inv.setTenantId(tenantId);
                                if (inv.getSale() != null) {
                                    Sale linkedSale = saleMap.get(inv.getSale().getId());
                                    if (linkedSale == null && inv.getSale().getSaleNumber() != null) {
                                        linkedSale = saleRepository
                                                .findByTenantIdAndSaleNumber(tenantId, inv.getSale().getSaleNumber())
                                                .orElse(null);
                                    }
                                    inv.setSale(linkedSale);
                                }
                                GstInvoice saved = gstInvoiceRepository.save(inv);
                                gstInvoiceMap.put(oldId, saved);
                                restoredCount++;
                            }
                        }
                    }

                    // 3. GST Invoice Items
                    List<?> invItemsRaw = (List<?>) gstMap.get("invoiceItems");
                    if (invItemsRaw != null) {
                        for (Object obj : invItemsRaw) {
                            GstInvoiceItem item = objectMapper.convertValue(obj, GstInvoiceItem.class);
                            GstInvoice parentInv = null;
                            if (item.getGstInvoice() != null) {
                                parentInv = gstInvoiceMap.get(item.getGstInvoice().getId());
                            }
                            if (parentInv != null) {
                                item.setId(null);
                                item.setTenantId(tenantId);
                                item.setGstInvoice(parentInv);
                                if (item.getSaleItem() != null && saleItemMap.containsKey(item.getSaleItem().getId())) {
                                    item.setSaleItem(saleItemMap.get(item.getSaleItem().getId()));
                                }
                                gstInvoiceItemRepository.save(item);
                                restoredCount++;
                            }
                        }
                    }

                    // 4. GST Credit / Debit Notes
                    List<?> notesRaw = (List<?>) gstMap.get("notes");
                    if (notesRaw != null) {
                        for (Object obj : notesRaw) {
                            GstCreditDebitNote note = objectMapper.convertValue(obj, GstCreditDebitNote.class);
                            GstCreditDebitNote existing = gstCreditDebitNoteRepository
                                    .findByTenantIdAndNoteNumber(tenantId, note.getNoteNumber()).orElse(null);
                            if (existing == null) {
                                note.setId(null);
                                note.setTenantId(tenantId);
                                if (note.getOriginalGstInvoice() != null) {
                                    GstInvoice orig = gstInvoiceMap.get(note.getOriginalGstInvoice().getId());
                                    if (orig == null && note.getOriginalGstInvoice().getInvoiceNumber() != null) {
                                        orig = gstInvoiceRepository.findByTenantIdAndInvoiceNumber(tenantId,
                                                note.getOriginalGstInvoice().getInvoiceNumber()).orElse(null);
                                    }
                                    if (orig != null) {
                                        note.setOriginalGstInvoice(orig);
                                    }
                                }
                                gstCreditDebitNoteRepository.save(note);
                                restoredCount++;
                            }
                        }
                    }

                    // 5. Purchases & ITC
                    List<?> purchRaw = (List<?>) gstMap.get("purchases");
                    if (purchRaw != null) {
                        for (Object obj : purchRaw) {
                            PurchaseGstEntry entry = objectMapper.convertValue(obj, PurchaseGstEntry.class);
                            Long oldId = entry.getId();
                            PurchaseGstEntry existing = purchaseGstEntryRepository
                                    .findByTenantIdAndSupplierGstinAndSupplierInvoiceNumber(
                                            tenantId, entry.getSupplierGstin(), entry.getSupplierInvoiceNumber())
                                    .orElse(null);
                            if (existing != null) {
                                purchaseEntryMap.put(oldId, existing);
                            } else {
                                entry.setId(null);
                                entry.setTenantId(tenantId);
                                PurchaseGstEntry saved = purchaseGstEntryRepository.save(entry);
                                purchaseEntryMap.put(oldId, saved);
                                restoredCount++;
                            }
                        }
                    }

                    // 6. Purchase Items
                    List<?> purchItemsRaw = (List<?>) gstMap.get("purchaseItems");
                    if (purchItemsRaw != null) {
                        for (Object obj : purchItemsRaw) {
                            PurchaseGstItem item = objectMapper.convertValue(obj, PurchaseGstItem.class);
                            PurchaseGstEntry parentEntry = null;
                            if (item.getPurchaseEntry() != null) {
                                parentEntry = purchaseEntryMap.get(item.getPurchaseEntry().getId());
                            }
                            if (parentEntry != null) {
                                item.setId(null);
                                item.setTenantId(tenantId);
                                item.setPurchaseEntry(parentEntry);
                                purchaseGstItemRepository.save(item);
                                restoredCount++;
                            }
                        }
                    }
                }
            }

            // Consume free restore if available
            entitlementService.consumeFreeRestore(tenantId);

            restoreLog.setStatus("COMPLETED");
            restoreLog.setProgressPercent(100);
            restoreLog.setRecordsRestored(restoredCount);
            restoreLog.setCompletedAt(clock.instant());
            return restoreLogRepository.save(restoreLog);

        } catch (Exception e) {
            log.error("Restore failed for tenant {}", tenantId, e);
            restoreLog.setStatus("FAILED");
            restoreLog.setErrorMessage(e.getMessage());
            restoreLog.setCompletedAt(clock.instant());
            restoreLogRepository.save(restoreLog);
            throw new RuntimeException("Selective restore failed: " + e.getMessage(), e);
        }
    }

    @Transactional(readOnly = true)
    public List<BackupRestoreLog> getRestoreLogs(String tenantId) {
        return restoreLogRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);
    }
}
