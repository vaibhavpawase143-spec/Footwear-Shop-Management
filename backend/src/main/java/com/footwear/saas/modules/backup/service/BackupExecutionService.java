package com.footwear.saas.modules.backup.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.footwear.saas.modules.backup.dto.BackupEntitlementDto;
import com.footwear.saas.modules.backup.dto.BackupRecordDto;
import com.footwear.saas.modules.backup.dto.CreateBackupRequestDto;
import com.footwear.saas.modules.backup.entity.BackupRecord;
import com.footwear.saas.modules.backup.repository.BackupRecordRepository;
import com.footwear.saas.modules.billing.repository.BillCustomizationRepository;
import com.footwear.saas.modules.gst.repository.*;
import com.footwear.saas.modules.gst.entity.*;
import com.footwear.saas.modules.catalog.repository.*;
import com.footwear.saas.modules.inventory.repository.InventoryRepository;
import com.footwear.saas.modules.inventory.repository.StockMovementRepository;
import com.footwear.saas.modules.pos.repository.SaleItemRepository;
import com.footwear.saas.modules.pos.repository.SalePaymentRepository;
import com.footwear.saas.modules.pos.repository.SaleRepository;
import com.footwear.saas.modules.returns.repository.ExchangeItemRepository;
import com.footwear.saas.modules.returns.repository.ProductReturnRepository;
import com.footwear.saas.modules.returns.repository.ReturnItemRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

@Service
public class BackupExecutionService {

    private static final Logger log = LoggerFactory.getLogger(BackupExecutionService.class);
    private static final Duration TOKEN_EXPIRY = Duration.ofMinutes(30);

    private final BackupRecordRepository backupRecordRepository;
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
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public BackupExecutionService(
            BackupRecordRepository backupRecordRepository,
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
            ObjectMapper objectMapper,
            Clock clock
    ) {
        this.backupRecordRepository = backupRecordRepository;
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
        this.objectMapper = objectMapper.copy();
        this.objectMapper.configure(com.fasterxml.jackson.databind.SerializationFeature.FAIL_ON_EMPTY_BEANS, false);
        this.clock = clock;
    }

    @Transactional
    public BackupRecordDto createBackup(String tenantId, String username, CreateBackupRequestDto request, String backupTypeOverride) {
        String backupType = (backupTypeOverride != null) ? backupTypeOverride :
                (request != null && request.getBackupType() != null ? request.getBackupType() : "FULL");

        // Gating: Only PRE_RESET or AUTO_DAILY can bypass paid check
        if (!"PRE_RESET".equals(backupType) && !"AUTO_DAILY".equals(backupType)) {
            BackupEntitlementDto entitlement = entitlementService.getEntitlement(tenantId);
            if (!entitlement.isCanBackup()) {
                throw new IllegalStateException("Tenant is not entitled to create database backups. Active subscription required.");
            }
        }

        List<String> categories = (request != null && request.getDataCategories() != null && !request.getDataCategories().isEmpty())
                ? request.getDataCategories()
                : List.of("CATALOG", "INVENTORY", "SALES", "RETURNS", "SETTINGS");

        // 1. Export Data to In-Memory Model (scoped query transaction)
        Map<String, Object> exportData = exportTenantData(tenantId, categories);

        // 2. Serialize to JSON (outside DB transaction)
        byte[] plainBytes;
        try {
            plainBytes = objectMapper.writeValueAsString(exportData).getBytes(StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new RuntimeException("Failed to serialize backup data", e);
        }

        // 3. Encrypt via AES-256 GCM (CPU crypto outside DB transaction)
        byte[] encryptedBytes = encryptionService.encrypt(plainBytes);

        // 4. Compute Checksum (outside DB transaction)
        String checksum = encryptionService.computeSha256Checksum(encryptedBytes);

        // 5. Store File (Decoupled from DB transaction - avoids holding connection during disk/network I/O with backoff)
        String backupNumber = "BKP-" + System.currentTimeMillis();
        String fileName = tenantId + "_" + backupNumber + ".enc";
        String storageRef = storageService.storeBackup(tenantId, fileName, encryptedBytes);

        // 6. Generate Temporary Download Token (30 mins)
        String downloadToken = UUID.randomUUID().toString();
        Instant tokenExpiry = clock.instant().plus(TOKEN_EXPIRY);

        // 7. Save BackupRecord in short isolated transaction
        String catJson;
        try {
            catJson = objectMapper.writeValueAsString(categories);
        } catch (Exception e) {
            catJson = "[]";
        }

        BackupRecord record = saveBackupRecord(tenantId, username, backupNumber, backupType, catJson, fileName,
                (long) encryptedBytes.length, storageRef, checksum, downloadToken, tokenExpiry);

        return mapToDto(record, categories);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> exportTenantData(String tenantId, List<String> categories) {
        Map<String, Object> exportData = new HashMap<>();
        exportData.put("tenantId", tenantId);
        exportData.put("timestamp", clock.instant().toString());
        exportData.put("categories", categories);

        if (categories.contains("CATALOG")) {
            Map<String, Object> catalog = new HashMap<>();
            catalog.put("brands", brandRepository.findByTenantIdOrderByNameAsc(tenantId));
            catalog.put("categories", categoryRepository.findByTenantIdAndParentIsNullOrderByNameAsc(tenantId));
            catalog.put("products", productRepository.findByTenantIdOrderByCreatedAtDesc(tenantId));
            catalog.put("variants", variantRepository.findByTenantIdOrderByCreatedAtDesc(tenantId));
            exportData.put("CATALOG", catalog);
        }

        if (categories.contains("INVENTORY")) {
            Map<String, Object> inventory = new HashMap<>();
            inventory.put("inventory", inventoryRepository.findByTenantId(tenantId));
            inventory.put("movements", stockMovementRepository.findByTenantIdOrderByCreatedAtDesc(tenantId));
            exportData.put("INVENTORY", inventory);
        }

        if (categories.contains("SALES")) {
            Map<String, Object> sales = new HashMap<>();
            sales.put("sales", saleRepository.findByTenantIdOrderByCreatedAtDesc(tenantId));
            sales.put("items", saleItemRepository.findByTenantId(tenantId));
            sales.put("payments", salePaymentRepository.findByTenantId(tenantId));
            exportData.put("SALES", sales);
        }

        if (categories.contains("RETURNS")) {
            Map<String, Object> returns = new HashMap<>();
            returns.put("returns", returnRepository.findByTenantIdOrderByReturnDateDesc(tenantId));
            returns.put("items", returnItemRepository.findByTenantId(tenantId));
            returns.put("exchanges", exchangeItemRepository.findByTenantId(tenantId));
            exportData.put("RETURNS", returns);
        }

        if (categories.contains("SETTINGS")) {
            Map<String, Object> settings = new HashMap<>();
            settings.put("billCustomizations", billCustomizationRepository.findByTenantId(tenantId).orElse(null));
            settings.put("gstSettings", shopGstSettingRepository.findByTenantId(tenantId).orElse(null));
            exportData.put("SETTINGS", settings);
        }

        if (categories.contains("GST") || categories.contains("SALES")) {
            Map<String, Object> gstData = new HashMap<>();
            gstData.put("invoices", gstInvoiceRepository.findByTenantIdOrderByCreatedAtDesc(tenantId));
            gstData.put("invoiceItems", gstInvoiceItemRepository.findByTenantId(tenantId));
            gstData.put("notes", gstCreditDebitNoteRepository.findByTenantIdOrderByCreatedAtDesc(tenantId));
            gstData.put("noteItems", gstCreditDebitNoteItemRepository.findByTenantId(tenantId));
            gstData.put("purchases", purchaseGstEntryRepository.findByTenantIdOrderBySupplierInvoiceDateDesc(tenantId));
            gstData.put("purchaseItems", purchaseGstItemRepository.findByTenantId(tenantId));
            gstData.put("rates", gstRateRepository.findActiveRatesForTenant(tenantId));
            gstData.put("categorySettings", gstCategorySettingRepository.findByTenantId(tenantId));
            gstData.put("productSettings", gstProductSettingRepository.findByTenantId(tenantId));
            exportData.put("GST", gstData);
        }

        return exportData;
    }

    @Transactional
    public BackupRecord saveBackupRecord(String tenantId, String username, String backupNumber, String backupType,
                                         String catJson, String fileName, long fileSizeBytes, String storageRef,
                                         String checksum, String downloadToken, Instant tokenExpiry) {
        BackupRecord record = BackupRecord.builder()
                .tenantId(tenantId)
                .backupNumber(backupNumber)
                .backupType(backupType)
                .dataCategories(catJson)
                .fileName(fileName)
                .fileSizeBytes(fileSizeBytes)
                .storageProvider("GOOGLE_DRIVE")
                .googleDriveFileId(storageRef)
                .encryptionAlgorithm("AES-256-GCM")
                .checksumSha256(checksum)
                .status("COMPLETED")
                .retryCount(0)
                .downloadToken(downloadToken)
                .tokenExpiresAt(tokenExpiry)
                .isCloud(true)
                .isTestRestorePassed(false)
                .createdBy(username)
                .build();

        record = backupRecordRepository.save(record);

        // Update tenant storage used
        entitlementService.updateStorageUsed(tenantId, fileSizeBytes);

        return record;
    }

    @Transactional(readOnly = true)
    public List<BackupRecordDto> getBackups(String tenantId) {
        List<BackupRecord> records = backupRecordRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);
        List<BackupRecordDto> dtos = new ArrayList<>();
        for (BackupRecord record : records) {
            List<String> categories = parseCategories(record.getDataCategories());
            dtos.add(mapToDto(record, categories));
        }
        return dtos;
    }

    @Transactional
    public String generateDownloadToken(String tenantId, Long backupId) {
        BackupRecord record = backupRecordRepository.findByIdAndTenantId(backupId, tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Backup record not found"));

        String token = UUID.randomUUID().toString();
        record.setDownloadToken(token);
        record.setTokenExpiresAt(clock.instant().plus(TOKEN_EXPIRY));
        backupRecordRepository.save(record);
        return token;
    }

    @Transactional(readOnly = true)
    public byte[] downloadBackupByToken(String token, boolean decrypt) {
        BackupRecord record = backupRecordRepository.findByDownloadTokenAndTokenExpiresAtAfter(token, clock.instant())
                .orElseThrow(() -> new IllegalArgumentException("Invalid or expired download link"));

        byte[] encryptedData = storageService.retrieveBackup(record.getTenantId(), record.getGoogleDriveFileId(), record.getFileName());

        // Verify checksum
        String actualChecksum = encryptionService.computeSha256Checksum(encryptedData);
        if (!actualChecksum.equalsIgnoreCase(record.getChecksumSha256())) {
            throw new IllegalStateException("Backup integrity check failed: Checksum mismatch");
        }

        if (decrypt) {
            return encryptionService.decrypt(encryptedData);
        }
        return encryptedData;
    }

    @Transactional
    public void deleteBackup(String tenantId, Long backupId) {
        BackupRecord record = backupRecordRepository.findByIdAndTenantId(backupId, tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Backup record not found"));

        storageService.deleteBackupFile(tenantId, record.getGoogleDriveFileId(), record.getFileName());
        entitlementService.updateStorageUsed(tenantId, -record.getFileSizeBytes());
        backupRecordRepository.delete(record);
    }

    private List<String> parseCategories(String json) {
        try {
            return objectMapper.readValue(json, List.class);
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    private BackupRecordDto mapToDto(BackupRecord record, List<String> categories) {
        return BackupRecordDto.builder()
                .id(record.getId())
                .backupNumber(record.getBackupNumber())
                .backupType(record.getBackupType())
                .dataCategories(categories)
                .fileName(record.getFileName())
                .fileSizeBytes(record.getFileSizeBytes())
                .storageProvider(record.getStorageProvider())
                .encryptionAlgorithm(record.getEncryptionAlgorithm())
                .checksumSha256(record.getChecksumSha256())
                .status(record.getStatus())
                .retryCount(record.getRetryCount())
                .errorMessage(record.getErrorMessage())
                .isCloud(record.getIsCloud())
                .isTestRestorePassed(record.getIsTestRestorePassed())
                .createdBy(record.getCreatedBy())
                .createdAt(record.getCreatedAt())
                .downloadUrl("/api/v1/backup/download?token=" + record.getDownloadToken())
                .tokenExpiresAt(record.getTokenExpiresAt())
                .build();
    }
}
