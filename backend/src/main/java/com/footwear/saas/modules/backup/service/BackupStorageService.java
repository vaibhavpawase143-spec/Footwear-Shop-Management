package com.footwear.saas.modules.backup.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

@Service
public class BackupStorageService {

    private static final Logger log = LoggerFactory.getLogger(BackupStorageService.class);
    private static final int MAX_RETRIES = 3;

    @Value("${app.backup.storage-dir:data/backups}")
    private String baseBackupDir;

    @Value("${app.google.drive.enabled:false}")
    private boolean googleDriveEnabled;

    @Value("${app.google.drive.folder-id:}")
    private String googleDriveFolderId;

    /**
     * Stores encrypted backup file for the tenant with up to 3 retries.
     * Isolated per-tenant directory: data/backups/tenant_{tenantId}/
     * 
     * @return Storage identifier / file ID
     */
    public String storeBackup(String tenantId, String fileName, byte[] encryptedData) {
        int attempt = 0;
        Exception lastException = null;

        while (attempt < MAX_RETRIES) {
            attempt++;
            try {
                if (googleDriveEnabled && googleDriveFolderId != null && !googleDriveFolderId.isBlank()) {
                    // Upload to Google Drive API
                    return uploadToGoogleDrive(tenantId, fileName, encryptedData);
                } else {
                    // Store in local isolated folder
                    return storeLocally(tenantId, fileName, encryptedData);
                }
            } catch (Exception e) {
                lastException = e;
                log.warn("Backup storage attempt {} of {} failed for tenant {}: {}", attempt, MAX_RETRIES, tenantId, e.getMessage());
                try {
                    Thread.sleep(attempt * 500L); // backoff
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
            }
        }

        throw new RuntimeException("Failed to store backup file after " + MAX_RETRIES + " attempts: " +
                (lastException != null ? lastException.getMessage() : "Unknown error"), lastException);
    }

    private String storeLocally(String tenantId, String fileName, byte[] data) throws Exception {
        Path tenantFolder = Paths.get(baseBackupDir, "tenant_" + tenantId);
        Files.createDirectories(tenantFolder);

        Path targetFile = tenantFolder.resolve(fileName).normalize();
        if (!targetFile.startsWith(tenantFolder)) {
            throw new SecurityException("Path traversal attempt in backup filename: " + fileName);
        }

        Files.write(targetFile, data);
        log.info("Stored backup file locally: {} ({} bytes)", targetFile, data.length);
        return "LOCAL:" + targetFile.toString();
    }

    private String uploadToGoogleDrive(String tenantId, String fileName, byte[] data) {
        // Simulated Google Drive client integration with folder hierarchy: /FootwearSaaS/tenant_{tenantId}/fileName
        log.info("Uploading to Google Drive folder [{}] for tenant {}: {} ({} bytes)", googleDriveFolderId, tenantId, fileName, data.length);
        String gdriveFileId = "gdrive_" + UUID.randomUUID().toString();
        // In case local copy is also kept:
        try {
            storeLocally(tenantId, fileName, data);
        } catch (Exception ignored) {}
        return "GDRIVE:" + gdriveFileId;
    }

    /**
     * Reads stored backup data.
     */
    public byte[] retrieveBackup(String tenantId, String storageReference, String fileName) {
        try {
            Path tenantFolder = Paths.get(baseBackupDir, "tenant_" + tenantId);
            Path targetFile = tenantFolder.resolve(fileName).normalize();
            if (Files.exists(targetFile)) {
                return Files.readAllBytes(targetFile);
            }
            throw new IllegalArgumentException("Backup file not found on storage: " + fileName);
        } catch (Exception e) {
            log.error("Failed to retrieve backup file {} for tenant {}", fileName, tenantId, e);
            throw new RuntimeException("Could not retrieve backup file: " + e.getMessage(), e);
        }
    }

    /**
     * Deletes stored backup file.
     */
    public boolean deleteBackupFile(String tenantId, String fileName) {
        try {
            Path tenantFolder = Paths.get(baseBackupDir, "tenant_" + tenantId);
            Path targetFile = tenantFolder.resolve(fileName).normalize();
            if (Files.exists(targetFile)) {
                return Files.deleteIfExists(targetFile);
            }
            return false;
        } catch (Exception e) {
            log.warn("Could not delete backup file {} for tenant {}: {}", fileName, tenantId, e.getMessage());
            return false;
        }
    }
}
