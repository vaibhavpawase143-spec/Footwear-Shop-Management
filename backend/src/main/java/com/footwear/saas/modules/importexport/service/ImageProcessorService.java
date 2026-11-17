package com.footwear.saas.modules.importexport.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

@Service
public class ImageProcessorService {

    private static final Logger log = LoggerFactory.getLogger(ImageProcessorService.class);

    @Value("${app.upload.dir:uploads/products}")
    private String baseUploadDir;

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(".jpg", ".jpeg", ".png", ".webp");
    private static final long MAX_ZIP_SIZE = 50 * 1024 * 1024; // 50MB

    /**
     * Extracts images from a ZIP file and matches them to article numbers.
     * Example: "ART-SP-001.jpg" -> articleNumber: "ART-SP-001", URL: "/api/v1/public/images/..."
     * 
     * @return Map of articleNumber -> imageUrl
     */
    public Map<String, String> processProductImageZip(MultipartFile zipFile, String tenantId) {
        if (zipFile == null || zipFile.isEmpty()) {
            return Collections.emptyMap();
        }

        if (zipFile.getSize() > MAX_ZIP_SIZE) {
            throw new IllegalArgumentException("Image ZIP file exceeds 50MB limit");
        }

        Map<String, String> articleImageMap = new HashMap<>();
        Path tenantUploadPath = Paths.get(baseUploadDir, tenantId);

        try {
            Files.createDirectories(tenantUploadPath);

            try (InputStream is = zipFile.getInputStream();
                 ZipInputStream zis = new ZipInputStream(is)) {

                ZipEntry entry;
                byte[] buffer = new byte[8192];

                while ((entry = zis.getNextEntry()) != null) {
                    if (entry.isDirectory()) {
                        continue;
                    }

                    String entryName = entry.getName();
                    // Strip path components
                    int lastSlash = Math.max(entryName.lastIndexOf('/'), entryName.lastIndexOf('\\'));
                    if (lastSlash >= 0) {
                        entryName = entryName.substring(lastSlash + 1);
                    }

                    if (entryName.startsWith(".") || entryName.startsWith("__MACOSX")) {
                        continue;
                    }

                    int dotIndex = entryName.lastIndexOf('.');
                    if (dotIndex == -1) continue;

                    String extension = entryName.substring(dotIndex).toLowerCase();
                    if (!ALLOWED_EXTENSIONS.contains(extension)) {
                        continue;
                    }

                    String articleNumber = entryName.substring(0, dotIndex).trim();
                    if (articleNumber.isEmpty()) continue;

                    // Safe filename to prevent zip slip
                    String safeFileName = UUID.randomUUID().toString() + "_" + articleNumber + extension;
                    Path targetFile = tenantUploadPath.resolve(safeFileName).normalize();

                    // Security check: ensure target is within tenantUploadPath
                    if (!targetFile.startsWith(tenantUploadPath)) {
                        log.warn("Blocked potential zip slip path: {}", entry.getName());
                        continue;
                    }

                    try (FileOutputStream fos = new FileOutputStream(targetFile.toFile())) {
                        int len;
                        while ((len = zis.read(buffer)) > 0) {
                            fos.write(buffer, 0, len);
                        }
                    }

                    String imageUrl = "/api/v1/public/images/" + tenantId + "/" + safeFileName;
                    articleImageMap.put(articleNumber, imageUrl);
                    log.info("Extracted image for article {}: {}", articleNumber, imageUrl);
                }
            }
        } catch (Exception e) {
            log.error("Failed to extract product image zip for tenant {}", tenantId, e);
            throw new RuntimeException("Could not extract image ZIP archive: " + e.getMessage(), e);
        }

        return articleImageMap;
    }
}
