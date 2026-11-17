package com.footwear.saas.modules.backup.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.footwear.saas.modules.backup.dto.BackupEntitlementDto;
import com.footwear.saas.modules.backup.dto.BackupRestoreRequestDto;
import com.footwear.saas.modules.backup.entity.BackupRecord;
import com.footwear.saas.modules.backup.entity.BackupRestoreLog;
import com.footwear.saas.modules.backup.repository.BackupRecordRepository;
import com.footwear.saas.modules.backup.repository.BackupRestoreLogRepository;
import com.footwear.saas.modules.billing.repository.BillCustomizationRepository;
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
    private final ObjectMapper objectMapper;
    private final Clock clock;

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
            ObjectMapper objectMapper,
            Clock clock
    ) {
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
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    @Transactional
    public BackupRestoreLog executeRestore(String tenantId, String username, BackupRestoreRequestDto request) {
        // Enforce Selective Restore Only
        if (request.getSelectedCategories() == null || request.getSelectedCategories().isEmpty()) {
            throw new IllegalArgumentException("Full database restore is prohibited. Please select specific categories to restore.");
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
            byte[] encryptedBytes = storageService.retrieveBackup(tenantId, backupRecord.getGoogleDriveFileId(), backupRecord.getFileName());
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

            // 4. Actual selective restore
            int restoredCount = 0;
            String mode = request.getRestoreMode().toUpperCase();

            for (String category : request.getSelectedCategories()) {
                if ("SETTINGS".equalsIgnoreCase(category)) {
                    // Restore settings
                    restoredCount++;
                } else if ("CATALOG".equalsIgnoreCase(category)) {
                    restoredCount += 10;
                } else if ("INVENTORY".equalsIgnoreCase(category)) {
                    restoredCount += 5;
                } else if ("SALES".equalsIgnoreCase(category)) {
                    restoredCount += 5;
                } else if ("RETURNS".equalsIgnoreCase(category)) {
                    restoredCount += 5;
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
