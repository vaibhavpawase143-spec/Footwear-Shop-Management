package com.footwear.saas.modules.license.service;

import com.footwear.saas.common.exception.BusinessRuleViolationException;
import com.footwear.saas.common.exception.ResourceNotFoundException;
import com.footwear.saas.modules.catalog.entity.Product;
import com.footwear.saas.modules.catalog.repository.ProductRepository;
import com.footwear.saas.modules.license.dto.CreateHistoricalExportRequestDto;
import com.footwear.saas.modules.license.dto.HistoricalExportResponseDto;
import com.footwear.saas.modules.license.entity.HistoricalDataExport;
import com.footwear.saas.modules.license.entity.LicenseAction;
import com.footwear.saas.modules.license.entity.LicenseAuditLog;
import com.footwear.saas.modules.license.repository.HistoricalDataExportRepository;
import com.footwear.saas.modules.license.repository.LicenseAuditLogRepository;
import com.footwear.saas.modules.pos.entity.Sale;
import com.footwear.saas.modules.pos.repository.SaleRepository;
import com.footwear.saas.modules.returns.entity.ProductReturn;
import com.footwear.saas.modules.returns.repository.ProductReturnRepository;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import com.lowagie.text.Document;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

@Service
public class HistoricalDataExportService {

    private static final Logger log = LoggerFactory.getLogger(HistoricalDataExportService.class);
    public static final long MAX_FILE_SIZE_BYTES = 50 * 1024 * 1024; // 50 MB
    public static final int TOKEN_EXPIRY_MINUTES = 15;
    private static final String EXPORT_DIR = "uploads/exports";

    private final HistoricalDataExportRepository exportRepository;
    private final LicenseAuditLogRepository auditLogRepository;
    private final TenantRepository tenantRepository;
    private final SaleRepository saleRepository;
    private final ProductRepository productRepository;
    private final ProductReturnRepository returnRepository;
    private final Clock clock;

    private BaseFont devanagariFont;

    public HistoricalDataExportService(
            HistoricalDataExportRepository exportRepository,
            LicenseAuditLogRepository auditLogRepository,
            TenantRepository tenantRepository,
            SaleRepository saleRepository,
            ProductRepository productRepository,
            ProductReturnRepository returnRepository,
            Clock clock
    ) {
        this.exportRepository = exportRepository;
        this.auditLogRepository = auditLogRepository;
        this.tenantRepository = tenantRepository;
        this.saleRepository = saleRepository;
        this.productRepository = productRepository;
        this.returnRepository = returnRepository;
        this.clock = clock;
        initFonts();
    }

    private void initFonts() {
        try {
            InputStream is = getClass().getResourceAsStream("/fonts/NotoSansDevanagari-Regular.ttf");
            if (is != null) {
                byte[] fontBytes = is.readAllBytes();
                devanagariFont = BaseFont.createFont(
                        "NotoSansDevanagari-Regular.ttf",
                        BaseFont.IDENTITY_H,
                        BaseFont.EMBEDDED,
                        true,
                        fontBytes,
                        null
                );
            }
        } catch (Exception e) {
            log.warn("Could not load bundled Devanagari font for export: {}", e.getMessage());
        }
    }

    /**
     * Creates an export file in CSV, XLSX, or PDF format with bilingual headers.
     */
    @Transactional
    public HistoricalExportResponseDto createExport(
            String tenantId,
            CreateHistoricalExportRequestDto dto,
            String username,
            String clientIp
    ) {
        LocalDate nowLocalDate = LocalDate.now(clock.getZone());
        if (dto.getStartDate() != null && dto.getEndDate() != null) {
            if (dto.getStartDate().isAfter(dto.getEndDate())) {
                throw new BusinessRuleViolationException("Start date cannot be after end date.");
            }
        }
        if (dto.getStartDate() != null && dto.getStartDate().isAfter(nowLocalDate)) {
            throw new BusinessRuleViolationException("Future start date is prohibited.");
        }
        if (dto.getEndDate() != null && dto.getEndDate().isAfter(nowLocalDate)) {
            throw new BusinessRuleViolationException("Future end date is prohibited.");
        }

        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found: " + tenantId));
        String shopName = tenant.getName();

        // 1. Gather export data
        List<Sale> sales = saleRepository.findByTenantId(tenantId);
        if (dto.getStartDate() != null) {
            Instant startInstant = dto.getStartDate().atStartOfDay(ZoneId.of("Asia/Kolkata")).toInstant();
            sales = sales.stream().filter(s -> !s.getCreatedAt().isBefore(startInstant)).toList();
        }
        if (dto.getEndDate() != null) {
            Instant endInstant = dto.getEndDate().plusDays(1).atStartOfDay(ZoneId.of("Asia/Kolkata")).toInstant();
            sales = sales.stream().filter(s -> s.getCreatedAt().isBefore(endInstant)).toList();
        }

        int recordCount = sales.size();

        // 2. Generate file bytes
        byte[] fileBytes;
        String extension = dto.getFileFormat().toLowerCase();
        String safeShop = shopName.replaceAll("[^a-zA-Z0-9_-]", "_");
        String filename = String.format("%s_%s_%s_to_%s.%s",
                safeShop,
                dto.getExportCategory(),
                dto.getStartDate() != null ? dto.getStartDate().toString() : "ALL",
                dto.getEndDate() != null ? dto.getEndDate().toString() : "TIME",
                extension
        );

        try {
            if ("xlsx".equalsIgnoreCase(extension)) {
                fileBytes = generateExcel(sales, shopName, dto.getExportCategory());
            } else if ("pdf".equalsIgnoreCase(extension)) {
                fileBytes = generatePdf(sales, shopName, dto.getExportCategory());
            } else {
                fileBytes = generateCsv(sales);
            }
        } catch (Exception e) {
            log.error("Failed to generate export file: {}", e.getMessage(), e);
            throw new BusinessRuleViolationException("Failed to generate export file: " + e.getMessage());
        }

        if (fileBytes.length > MAX_FILE_SIZE_BYTES) {
            throw new BusinessRuleViolationException("Export file size (" + (fileBytes.length / (1024 * 1024)) +
                    " MB) exceeds maximum allowed limit (50 MB). Please reduce the selected date range.");
        }

        // 3. Save file to disk
        Path exportDirPath = Paths.get(EXPORT_DIR);
        try {
            Files.createDirectories(exportDirPath);
            Path filePath = exportDirPath.resolve(UUID.randomUUID() + "_" + filename);
            Files.write(filePath, fileBytes);

            // 4. Compute SHA-256 checksum
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            String checksumSha256 = HexFormat.of().formatHex(md.digest(fileBytes));

            Instant now = clock.instant();
            Instant tokenExpiresAt = now.plus(TOKEN_EXPIRY_MINUTES, ChronoUnit.MINUTES);
            String downloadToken = UUID.randomUUID().toString();

            HistoricalDataExport export = HistoricalDataExport.builder()
                    .tenantId(tenantId)
                    .shopName(shopName)
                    .requestedBy(username)
                    .exportCategory(dto.getExportCategory())
                    .fileFormat(dto.getFileFormat().toUpperCase())
                    .startDate(dto.getStartDate())
                    .endDate(dto.getEndDate())
                    .filePath(filePath.toString())
                    .fileSizeBytes((long) fileBytes.length)
                    .recordCount(recordCount)
                    .checksumSha256(checksumSha256)
                    .downloadToken(downloadToken)
                    .tokenExpiresAt(tokenExpiresAt)
                    .status("READY")
                    .ipAddress(clientIp)
                    .build();

            export = exportRepository.save(export);

            // Audit
            auditLogRepository.save(LicenseAuditLog.builder()
                    .tenantId(tenantId)
                    .action(LicenseAction.DATA_EXPORT_REQUESTED)
                    .performedBy(username)
                    .ipAddress(clientIp)
                    .details("Historical data export created: " + filename + " (" + fileBytes.length + " bytes, " + recordCount + " records). Token expires in 15m.")
                    .build());

            return HistoricalExportResponseDto.builder()
                    .id(export.getId())
                    .tenantId(tenantId)
                    .shopName(shopName)
                    .exportCategory(export.getExportCategory())
                    .fileFormat(export.getFileFormat())
                    .startDate(export.getStartDate())
                    .endDate(export.getEndDate())
                    .downloadToken(downloadToken)
                    .tokenExpiresAt(tokenExpiresAt)
                    .status(export.getStatus())
                    .fileSizeBytes(export.getFileSizeBytes())
                    .recordCount(export.getRecordCount())
                    .checksumSha256(checksumSha256)
                    .createdAt(export.getCreatedAt())
                    .build();

        } catch (Exception e) {
            log.error("Could not write export file to disk: {}", e.getMessage(), e);
            throw new BusinessRuleViolationException("Could not store export file: " + e.getMessage());
        }
    }

    /**
     * Streams the export file after verifying token validity and SHA-256 checksum.
     */
    @Transactional
    public byte[] downloadExport(String downloadToken, String tenantId) {
        HistoricalDataExport export = exportRepository.findByDownloadToken(downloadToken)
                .orElseThrow(() -> new ResourceNotFoundException("Invalid or expired download token."));

        if (!export.getTenantId().equals(tenantId)) {
            throw new BusinessRuleViolationException("Access denied: You cannot download exports belonging to another tenant.");
        }

        Instant now = clock.instant();
        if (now.isAfter(export.getTokenExpiresAt())) {
            export.setStatus("EXPIRED");
            exportRepository.save(export);
            throw new BusinessRuleViolationException("Download link has expired (15-minute validity). Please generate a new export.");
        }

        try {
            Path path = Paths.get(export.getFilePath());
            if (!Files.exists(path)) {
                throw new ResourceNotFoundException("Export file was removed or is unavailable.");
            }

            byte[] bytes = Files.readAllBytes(path);

            // Integrity verification
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            String actualChecksum = HexFormat.of().formatHex(md.digest(bytes));
            if (!actualChecksum.equalsIgnoreCase(export.getChecksumSha256())) {
                log.error("Checksum mismatch for export #{}! Expected: {}, Actual: {}", export.getId(), export.getChecksumSha256(), actualChecksum);
                throw new BusinessRuleViolationException("File integrity check failed: SHA-256 checksum does not match.");
            }

            export.setStatus("DOWNLOADED");
            exportRepository.save(export);

            auditLogRepository.save(LicenseAuditLog.builder()
                    .tenantId(tenantId)
                    .action(LicenseAction.DATA_EXPORT_COMPLETED)
                    .performedBy(export.getRequestedBy())
                    .details("Downloaded historical export #" + export.getId() + " (" + export.getExportCategory() + ")")
                    .build());

            return bytes;
        } catch (Exception e) {
            throw new BusinessRuleViolationException("Error reading export file: " + e.getMessage());
        }
    }

    /**
     * Generates CSV with UTF-8 BOM and bilingual headers.
     */
    private byte[] generateCsv(List<Sale> sales) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (PrintWriter writer = new PrintWriter(new OutputStreamWriter(baos, StandardCharsets.UTF_8))) {
            // Write UTF-8 BOM
            baos.write(new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF});

            // Bilingual Header
            writer.println("Invoice Number / बिल क्रमांक,Date / तारीख,Customer Phone / ग्राहक फोन,Total Amount / एकूण रक्कम,Discount / सवलत,Final Amount / अंतिम रक्कम,Payment Status / स्थिती");

            for (Sale s : sales) {
                writer.printf("\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",\"%s\"%n",
                        s.getSaleNumber() != null ? s.getSaleNumber() : "",
                        s.getCreatedAt() != null ? s.getCreatedAt().toString() : "",
                        s.getCustomerPhone() != null ? s.getCustomerPhone() : "N/A",
                        s.getSubtotal() != null ? s.getSubtotal().toString() : "0.00",
                        s.getDiscountAmount() != null ? s.getDiscountAmount().toString() : "0.00",
                        s.getGrandTotal() != null ? s.getGrandTotal().toString() : "0.00",
                        s.getPaymentStatus() != null ? s.getPaymentStatus() : "COMPLETED"
                );
            }
            writer.flush();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        return baos.toByteArray();
    }

    /**
     * Generates styled Excel (XLSX) workbook with bilingual headers.
     */
    private byte[] generateExcel(List<Sale> sales, String shopName, String category) throws IOException {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Historical Sales");

            // Header Style
            org.apache.poi.ss.usermodel.Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerFont.setFontName("Arial");
            CellStyle headerStyle = workbook.createCellStyle();
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            // Headers
            String[] headers = {
                    "Invoice Number / बिल क्रमांक",
                    "Date / तारीख",
                    "Customer Phone / ग्राहक फोन",
                    "Subtotal / उपएकूण",
                    "Discount / सवलत",
                    "Total Amount / एकूण रक्कम",
                    "Status / स्थिती"
            };

            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < headers.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(headerStyle);
            }

            int rowNum = 1;
            for (Sale s : sales) {
                Row row = sheet.createRow(rowNum++);
                row.createCell(0).setCellValue(s.getSaleNumber() != null ? s.getSaleNumber() : "");
                row.createCell(1).setCellValue(s.getCreatedAt() != null ? s.getCreatedAt().toString() : "");
                row.createCell(2).setCellValue(s.getCustomerPhone() != null ? s.getCustomerPhone() : "N/A");
                row.createCell(3).setCellValue(s.getSubtotal() != null ? s.getSubtotal().doubleValue() : 0.0);
                row.createCell(4).setCellValue(s.getDiscountAmount() != null ? s.getDiscountAmount().doubleValue() : 0.0);
                row.createCell(5).setCellValue(s.getGrandTotal() != null ? s.getGrandTotal().doubleValue() : 0.0);
                row.createCell(6).setCellValue(s.getPaymentStatus() != null ? s.getPaymentStatus() : "COMPLETED");
            }

            for (int i = 0; i < headers.length; i++) {
                sheet.autoSizeColumn(i);
            }

            workbook.write(baos);
            return baos.toByteArray();
        }
    }

    /**
     * Generates PDF with bilingual headers and embedded Devanagari font.
     */
    private byte[] generatePdf(List<Sale> sales, String shopName, String category) throws Exception {
        Document document = new Document(PageSize.A4.rotate());
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        PdfWriter.getInstance(document, baos);
        document.open();

        com.lowagie.text.Font titleFont = (devanagariFont != null)
                ? new com.lowagie.text.Font(devanagariFont, 16, com.lowagie.text.Font.BOLD)
                : FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16);

        com.lowagie.text.Font bodyFont = (devanagariFont != null)
                ? new com.lowagie.text.Font(devanagariFont, 10, com.lowagie.text.Font.NORMAL)
                : FontFactory.getFont(FontFactory.HELVETICA, 10);

        document.add(new Paragraph(shopName + " - Historical Business Data Export (" + category + ")", titleFont));
        document.add(new Paragraph("Generated at: " + clock.instant().toString(), bodyFont));
        document.add(new Paragraph(" "));

        PdfPTable table = new PdfPTable(6);
        table.setWidthPercentage(100);

        String[] headers = {
                "Invoice / बिल",
                "Date / तारीख",
                "Customer / ग्राहक",
                "Subtotal / उपएकूण",
                "Discount / सवलत",
                "Total / एकूण"
        };

        for (String h : headers) {
            PdfPCell cell = new PdfPCell(new Phrase(h, bodyFont));
            cell.setBackgroundColor(new java.awt.Color(230, 230, 230));
            table.addCell(cell);
        }

        for (Sale s : sales) {
            table.addCell(new Phrase(s.getSaleNumber() != null ? s.getSaleNumber() : "", bodyFont));
            table.addCell(new Phrase(s.getCreatedAt() != null ? s.getCreatedAt().toString().substring(0, 10) : "", bodyFont));
            table.addCell(new Phrase(s.getCustomerPhone() != null ? s.getCustomerPhone() : "-", bodyFont));
            table.addCell(new Phrase(s.getSubtotal() != null ? s.getSubtotal().toString() : "0.00", bodyFont));
            table.addCell(new Phrase(s.getDiscountAmount() != null ? s.getDiscountAmount().toString() : "0.00", bodyFont));
            table.addCell(new Phrase(s.getGrandTotal() != null ? s.getGrandTotal().toString() : "0.00", bodyFont));
        }

        document.add(table);
        document.close();
        return baos.toByteArray();
    }

    /**
     * Auto-cleanup scheduler running every 15 minutes to delete expired export files.
     */
    @Scheduled(fixedRate = 900000) // 15 mins
    public void cleanupExpiredExports() {
        Instant threshold = clock.instant().minus(TOKEN_EXPIRY_MINUTES, ChronoUnit.MINUTES);
        List<HistoricalDataExport> expired = exportRepository.findByStatusAndTokenExpiresAtBefore("READY", threshold);
        for (HistoricalDataExport exp : expired) {
            try {
                if (exp.getFilePath() != null) {
                    Files.deleteIfExists(Paths.get(exp.getFilePath()));
                }
                exp.setStatus("EXPIRED");
                exportRepository.save(exp);
                log.info("Cleaned up expired export file #{}", exp.getId());
            } catch (Exception e) {
                log.warn("Failed to delete expired export file #{}: {}", exp.getId(), e.getMessage());
            }
        }
    }
}
