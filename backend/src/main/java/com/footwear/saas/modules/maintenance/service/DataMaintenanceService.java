package com.footwear.saas.modules.maintenance.service;

import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.backup.dto.BackupRecordDto;
import com.footwear.saas.modules.backup.entity.BackupRecord;
import com.footwear.saas.modules.backup.repository.BackupRecordRepository;
import com.footwear.saas.modules.backup.service.BackupExecutionService;
import com.footwear.saas.modules.importexport.entity.ProductImportDraft;
import com.footwear.saas.modules.importexport.repository.ProductImportDraftRepository;
import com.footwear.saas.modules.license.service.CriticalIncidentService;
import com.footwear.saas.modules.maintenance.dto.HardResetRequestDto;
import com.footwear.saas.modules.maintenance.dto.HardResetResultDto;
import com.footwear.saas.modules.maintenance.dto.SmartCleanupResultDto;
import com.footwear.saas.modules.maintenance.entity.DataCleanupLog;
import com.footwear.saas.modules.maintenance.entity.HardResetLog;
import com.footwear.saas.modules.maintenance.repository.DataCleanupLogRepository;
import com.footwear.saas.modules.maintenance.repository.HardResetLogRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

@Service
public class DataMaintenanceService {

    private static final Logger log = LoggerFactory.getLogger(DataMaintenanceService.class);
    public static final String REQUIRED_CONFIRMATION_PHRASE = "DELETE MY SHOP DATA";

    @PersistenceContext
    private EntityManager entityManager;

    private final DataCleanupLogRepository cleanupLogRepository;
    private final HardResetLogRepository hardResetLogRepository;
    private final ProductImportDraftRepository draftRepository;
    private final BackupExecutionService backupExecutionService;
    private final BackupRecordRepository backupRecordRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final CriticalIncidentService criticalIncidentService;
    private final Clock clock;

    public DataMaintenanceService(
            DataCleanupLogRepository cleanupLogRepository,
            HardResetLogRepository hardResetLogRepository,
            ProductImportDraftRepository draftRepository,
            BackupExecutionService backupExecutionService,
            BackupRecordRepository backupRecordRepository,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            CriticalIncidentService criticalIncidentService,
            Clock clock
    ) {
        this.cleanupLogRepository = cleanupLogRepository;
        this.hardResetLogRepository = hardResetLogRepository;
        this.draftRepository = draftRepository;
        this.backupExecutionService = backupExecutionService;
        this.backupRecordRepository = backupRecordRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.criticalIncidentService = criticalIncidentService;
        this.clock = clock;
    }

    @Transactional
    public SmartCleanupResultDto executeSmartCleanup(String tenantId, String initiatedBy) {
        Instant now = clock.instant();
        int draftsCleaned = 0;
        long bytesFreed = 0L;

        // Clean drafts whose recovery period has elapsed
        List<ProductImportDraft> expiredDrafts = draftRepository.findByTenantIdAndRecoveryUntilLessThanEqual(tenantId, now);
        for (ProductImportDraft draft : expiredDrafts) {
            bytesFreed += draft.getFileSizeBytes();
            draftRepository.delete(draft);
            draftsCleaned++;
        }

        DataCleanupLog cleanupLog = DataCleanupLog.builder()
                .tenantId(tenantId)
                .cleanupType("SMART_DAILY")
                .recordsCleaned(draftsCleaned)
                .storageFreedBytes(bytesFreed)
                .status("COMPLETED")
                .details("Cleaned " + draftsCleaned + " expired import drafts, freeing " + bytesFreed + " bytes")
                .initiatedBy(initiatedBy)
                .build();

        cleanupLog = cleanupLogRepository.save(cleanupLog);

        return SmartCleanupResultDto.builder()
                .cleanupType("SMART_DAILY")
                .recordsCleaned(draftsCleaned)
                .storageFreedBytes(bytesFreed)
                .details(cleanupLog.getDetails())
                .status("COMPLETED")
                .timestamp(cleanupLog.getCreatedAt())
                .build();
    }

    @Transactional
    public HardResetResultDto executeHardReset(String tenantId, String username, HardResetRequestDto request) {
        // 1. Enforce Exact Confirmation Phrase
        if (!REQUIRED_CONFIRMATION_PHRASE.equals(request.getConfirmationPhrase())) {
            throw new IllegalArgumentException("Invalid confirmation phrase. You must type exactly '" + REQUIRED_CONFIRMATION_PHRASE + "'.");
        }

        // 2. Security Check: Verify Shop Owner Password
        User user = userRepository.findByTenantIdAndUsername(tenantId, username)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new IllegalArgumentException("Authentication failed: Incorrect password provided for hard reset authorization.");
        }

        // 3. MANDATORY PRE-RESET CLOUD BACKUP
        log.warn("Initiating mandatory PRE-RESET backup for tenant {}", tenantId);
        BackupRecordDto preResetBackup = backupExecutionService.createBackup(tenantId, username, null, "PRE_RESET");
        BackupRecord backupEntity = backupRecordRepository.findById(preResetBackup.getId()).orElse(null);

        // 4. PURGE TENANT BUSINESS DATA IN STRICT TOPOLOGICAL DEPENDENCY ORDER
        // To prevent PostgreSQL Foreign Key violations (e.g. gst_invoices.sale_id ON DELETE RESTRICT),
        // child transactional entities must be purged before their referenced parent entities.
        int deletedSales = 0;
        int deletedProducts = 0;
        int deletedGstInvoices = 0;

        // Step 4.1: GST Credit/Debit Notes & Line Items (Children of GST Invoices)
        entityManager.createQuery("DELETE FROM GstCreditDebitNoteItem cdni WHERE cdni.tenantId = :t").setParameter("t", tenantId).executeUpdate();
        entityManager.createQuery("DELETE FROM GstCreditDebitNote cdn WHERE cdn.tenantId = :t").setParameter("t", tenantId).executeUpdate();

        // Step 4.2: GST Invoices & Line Items (Children of Sales via sale_id ON DELETE RESTRICT)
        entityManager.createQuery("DELETE FROM GstInvoiceItem gii WHERE gii.tenantId = :t").setParameter("t", tenantId).executeUpdate();
        // Defensive unlinking of sale_id prior to deletion
        entityManager.createQuery("UPDATE GstInvoice gi SET gi.sale = null WHERE gi.tenantId = :t").setParameter("t", tenantId).executeUpdate();
        deletedGstInvoices = entityManager.createQuery("DELETE FROM GstInvoice gi WHERE gi.tenantId = :t").setParameter("t", tenantId).executeUpdate();

        // Step 4.3: Purchase GST Entries & Items
        entityManager.createQuery("DELETE FROM PurchaseGstItem pgi WHERE pgi.tenantId = :t").setParameter("t", tenantId).executeUpdate();
        entityManager.createQuery("DELETE FROM PurchaseGstEntry pge WHERE pge.tenantId = :t").setParameter("t", tenantId).executeUpdate();

        // Step 4.4: GST Settings & Rates specific to Catalog
        entityManager.createQuery("DELETE FROM GstProductSetting gps WHERE gps.tenantId = :t").setParameter("t", tenantId).executeUpdate();
        entityManager.createQuery("DELETE FROM GstCategorySetting gcs WHERE gcs.tenantId = :t").setParameter("t", tenantId).executeUpdate();
        entityManager.createQuery("DELETE FROM GstRateHistory grh WHERE grh.tenantId = :t").setParameter("t", tenantId).executeUpdate();

        // Step 4.5: Returns & Exchanges (Children of Sales & ProductVariants)
        entityManager.createQuery("DELETE FROM ExchangeItem e WHERE e.tenantId = :t").setParameter("t", tenantId).executeUpdate();
        entityManager.createQuery("DELETE FROM ReturnItem r WHERE r.tenantId = :t").setParameter("t", tenantId).executeUpdate();
        entityManager.createQuery("DELETE FROM ProductReturn pr WHERE pr.tenantId = :t").setParameter("t", tenantId).executeUpdate();

        // Step 4.5b: Customer Ledger & Khata Transactions (Children of Sales & Customers)
        entityManager.createQuery("DELETE FROM CustomerLedgerEntry cle WHERE cle.tenantId = :t").setParameter("t", tenantId).executeUpdate();
        entityManager.createQuery("DELETE FROM CustomerPayment cp WHERE cp.tenantId = :t").setParameter("t", tenantId).executeUpdate();
        entityManager.createQuery("DELETE FROM CustomerPaymentSequence cps WHERE cps.tenantId = :t").setParameter("t", tenantId).executeUpdate();
        entityManager.createQuery("UPDATE Customer c SET c.currentBalance = 0 WHERE c.tenantId = :t").setParameter("t", tenantId).executeUpdate();

        // Step 4.6: Digital Invoices & Sales & Payments
        entityManager.createQuery("DELETE FROM InvoiceDeliveryLog idl WHERE idl.tenantId = :t").setParameter("t", tenantId).executeUpdate();
        entityManager.createQuery("DELETE FROM SalePayment sp WHERE sp.tenantId = :t").setParameter("t", tenantId).executeUpdate();
        entityManager.createQuery("DELETE FROM SaleItem si WHERE si.tenantId = :t").setParameter("t", tenantId).executeUpdate();
        deletedSales = entityManager.createQuery("DELETE FROM Sale s WHERE s.tenantId = :t").setParameter("t", tenantId).executeUpdate();

        // Step 4.7: Reset Invoice & Return Number Sequences
        entityManager.createQuery("DELETE FROM GstInvoiceSequence gis WHERE gis.tenantId = :t").setParameter("t", tenantId).executeUpdate();
        entityManager.createQuery("DELETE FROM GstCreditDebitNoteSequence cdns WHERE cdns.tenantId = :t").setParameter("t", tenantId).executeUpdate();
        entityManager.createQuery("DELETE FROM SaleSequence ss WHERE ss.tenantId = :t").setParameter("t", tenantId).executeUpdate();
        entityManager.createQuery("DELETE FROM ReturnSequence rs WHERE rs.tenantId = :t").setParameter("t", tenantId).executeUpdate();

        // Step 4.8: Stock Adjustments & Movements & Inventory (Children of ProductVariants)
        entityManager.createQuery("DELETE FROM StockAdjustmentItem sai WHERE sai.tenantId = :t").setParameter("t", tenantId).executeUpdate();
        entityManager.createQuery("DELETE FROM StockAdjustment sa WHERE sa.tenantId = :t").setParameter("t", tenantId).executeUpdate();
        entityManager.createQuery("DELETE FROM StockMovement sm WHERE sm.tenantId = :t").setParameter("t", tenantId).executeUpdate();
        entityManager.createQuery("DELETE FROM Inventory inv WHERE inv.tenantId = :t").setParameter("t", tenantId).executeUpdate();

        // Step 4.9: Catalog (Variants, Products)
        entityManager.createQuery("DELETE FROM ProductVariant pv WHERE pv.tenantId = :t").setParameter("t", tenantId).executeUpdate();
        deletedProducts = entityManager.createQuery("DELETE FROM Product p WHERE p.tenantId = :t").setParameter("t", tenantId).executeUpdate();

        // Step 4.10: Import drafts and history
        entityManager.createQuery("DELETE FROM ProductImportDraft d WHERE d.tenantId = :t").setParameter("t", tenantId).executeUpdate();
        entityManager.createQuery("DELETE FROM ProductImportHistory h WHERE h.tenantId = :t").setParameter("t", tenantId).executeUpdate();

        // Step 4.11: Reports & Analytics
        entityManager.createQuery("DELETE FROM ScheduledReport sr WHERE sr.tenantId = :t").setParameter("t", tenantId).executeUpdate();
        entityManager.createQuery("DELETE FROM SavedReport svr WHERE svr.tenantId = :t").setParameter("t", tenantId).executeUpdate();
        entityManager.createQuery("DELETE FROM BusinessPerformanceScore bps WHERE bps.tenantId = :t").setParameter("t", tenantId).executeUpdate();

        String summary = "Hard reset completed: Purged " + deletedSales + " sales, " + deletedProducts + " products, " + deletedGstInvoices + " GST invoices, and associated inventory/returns/reports. Preserved user logins, license, and backup history.";
        log.warn("Hard reset executed for tenant {}: {}", tenantId, summary);

        // 5. Notify Super Admin / Log Incident
        try {
            criticalIncidentService.reportIncident(
                    com.footwear.saas.modules.license.dto.CreateIncidentRequestDto.builder()
                            .severity("P2")
                            .title("Hard Reset Executed for Shop: " + tenantId)
                            .description("Hard Reset executed by user: " + username + ". Pre-reset backup number: " + preResetBackup.getBackupNumber())
                            .affectedTenants(tenantId)
                            .build(),
                    username
            );
        } catch (Exception e) {
            log.warn("Could not log automated critical incident for hard reset", e);
        }

        // 6. Record HardResetLog
        HardResetLog resetLog = HardResetLog.builder()
                .tenantId(tenantId)
                .preResetBackup(backupEntity)
                .recordsDeletedSummary(summary)
                .confirmationPhrase(request.getConfirmationPhrase())
                .status("COMPLETED")
                .initiatedBy(username)
                .adminNotificationSent(true)
                .build();
        resetLog = hardResetLogRepository.save(resetLog);

        return HardResetResultDto.builder()
                .status("COMPLETED")
                .preResetBackupNumber(preResetBackup.getBackupNumber())
                .deletedSummary(summary)
                .wizardReady(true)
                .timestamp(resetLog.getCreatedAt())
                .build();
    }

    @Transactional(readOnly = true)
    public List<DataCleanupLog> getCleanupLogs(String tenantId) {
        return cleanupLogRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);
    }

    @Transactional(readOnly = true)
    public List<HardResetLog> getHardResetLogs(String tenantId) {
        return hardResetLogRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);
    }
}
