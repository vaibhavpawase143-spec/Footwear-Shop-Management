package com.footwear.saas.modules.reports.export;

import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.gst.dto.GstReportSummaryDto;
import com.footwear.saas.modules.gst.dto.HsnSummaryDto;
import com.footwear.saas.modules.gst.service.GstReportService;
import com.footwear.saas.modules.inventory.entity.Inventory;
import com.footwear.saas.modules.inventory.repository.InventoryRepository;
import com.footwear.saas.modules.pos.repository.SaleItemRepository;
import com.footwear.saas.modules.reports.dto.*;
import com.footwear.saas.modules.reports.export.ReportExcelExporter.Styles;
import com.footwear.saas.modules.reports.repository.projection.BrandSalesProjection;
import com.footwear.saas.modules.reports.repository.projection.CategorySalesProjection;
import com.footwear.saas.modules.reports.service.PlatformConsolidationService;
import com.footwear.saas.modules.reports.service.ReportsAnalyticsService;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class ReportExportService {

    private static final Logger log = LoggerFactory.getLogger(ReportExportService.class);
    public static final int MAX_EXPORT_ROWS = 10_000;
    private static final ZoneId ASIA_KOLKATA = ZoneId.of("Asia/Kolkata");
    private static final Locale INDIA_LOCALE = new Locale("en", "IN");
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd-MMM-yyyy")
            .withZone(ASIA_KOLKATA);
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("dd-MMM-yyyy HH:mm:ss")
            .withZone(ASIA_KOLKATA);

    private final ReportsAnalyticsService analyticsService;
    private final GstReportService gstReportService;
    private final TenantRepository tenantRepository;
    private final SaleItemRepository saleItemRepository;
    private final InventoryRepository inventoryRepository;
    private final ReportExcelExporter excelExporter;
    private final ReportPdfExporter pdfExporter;
    private final ReportSecurityEvaluator securityEvaluator;
    private final PlatformConsolidationService platformConsolidationService;

    @Autowired(required = false)
    private com.footwear.saas.modules.reports.service.LocationConsolidationService locationConsolidationService;

    @Autowired(required = false)
    private com.footwear.saas.modules.locations.service.LocationService locationService;

    @Autowired(required = false)
    private com.footwear.saas.modules.locations.service.StockTransferService stockTransferService;

    public ReportExportService(
            ReportsAnalyticsService analyticsService,
            GstReportService gstReportService,
            TenantRepository tenantRepository,
            SaleItemRepository saleItemRepository,
            InventoryRepository inventoryRepository,
            ReportExcelExporter excelExporter,
            ReportPdfExporter pdfExporter,
            ReportSecurityEvaluator securityEvaluator
    ) {
        this(analyticsService, gstReportService, tenantRepository, saleItemRepository,
                inventoryRepository, excelExporter, pdfExporter, securityEvaluator, null);
    }

    @Autowired
    public ReportExportService(
            ReportsAnalyticsService analyticsService,
            GstReportService gstReportService,
            TenantRepository tenantRepository,
            SaleItemRepository saleItemRepository,
            InventoryRepository inventoryRepository,
            ReportExcelExporter excelExporter,
            ReportPdfExporter pdfExporter,
            ReportSecurityEvaluator securityEvaluator,
            PlatformConsolidationService platformConsolidationService
    ) {
        this.analyticsService = analyticsService;
        this.gstReportService = gstReportService;
        this.tenantRepository = tenantRepository;
        this.saleItemRepository = saleItemRepository;
        this.inventoryRepository = inventoryRepository;
        this.excelExporter = excelExporter;
        this.pdfExporter = pdfExporter;
        this.securityEvaluator = securityEvaluator;
        this.platformConsolidationService = platformConsolidationService;
    }

    public void validateRowLimit(int rowCount, String exportType) {
        if (rowCount > MAX_EXPORT_ROWS) {
            throw new IllegalArgumentException(
                    "Export row limit exceeded: requested " + rowCount + " rows exceeds maximum allowed limit of "
                            + MAX_EXPORT_ROWS + " rows for " + exportType + ". Please narrow the date filter."
            );
        }
    }

    private String getShopName(String tenantId) {
        return tenantRepository.findById(tenantId)
                .map(Tenant::getName)
                .orElse("Footwear Shop Management");
    }

    private String formatPeriod(Instant start, Instant end) {
        if (start == null && end == null) return "All Time";
        String s = start != null ? DATE_FORMATTER.format(start) : "Beginning";
        String e = end != null ? DATE_FORMATTER.format(end) : "Present";
        return s + " to " + e + " (Asia/Kolkata)";
    }

    private String formatInr(BigDecimal amount) {
        if (amount == null) return "₹0.00";
        NumberFormat nf = NumberFormat.getCurrencyInstance(INDIA_LOCALE);
        return nf.format(amount).replace("INR", "₹").trim();
    }

    // =========================================================================
    // 1. SALES OVERVIEW EXPORTS (Excel & PDF)
    // =========================================================================

    public byte[] exportSalesExcel(String tenantId, Instant start, Instant end, UserPrincipal principal) {
        return exportSalesExcel(tenantId, start, end, null, principal);
    }

    public byte[] exportSalesExcel(String tenantId, Instant start, Instant end, Long locationId, UserPrincipal principal) {
        securityEvaluator.validateExportAccess(tenantId, principal, "SALES");
        Long effectiveLocationId = resolveStaffExportLocation(tenantId, locationId, principal);
        String shopName = getShopName(tenantId);
        String period = formatPeriod(start, end);

        SalesOverviewDto overview = effectiveLocationId != null
                ? analyticsService.generateSalesOverview(tenantId, start, end, effectiveLocationId)
                : analyticsService.generateSalesOverview(tenantId, start, end);
        List<SalesTrendItemDto> trendList = analyticsService.generateSalesTrend(tenantId, start, end);
        List<HourlyRushItemDto> rushList = analyticsService.generateHourlyRush(tenantId, start, end);

        try (Workbook workbook = new XSSFWorkbook()) {
            Styles styles = excelExporter.createStyles(workbook);

            // Sheet 1: Sales Summary
            Sheet sheet1 = workbook.createSheet("Sales Summary");
            int r = excelExporter.writeReportHeader(sheet1, styles, shopName, "Sales Overview Summary", period,
                    "COGS and Profit are not tracked in the current database schema. Net Billing reflects Transaction-Period Net Billing Activity.");

            // Table Headers
            Row hRow = sheet1.createRow(r++);
            String[] headers = {"Metric", "Amount / Count", "Notes"};
            for (int i = 0; i < headers.length; i++) {
                Cell cell = hRow.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(styles.headerStyle);
            }

            Object[][] metrics = {
                    {"Total Invoices", overview.getTotalInvoices(), "Completed sales count"},
                    {"Gross Billing Amount", overview.getGrossBillingAmount(), "Total invoice value including tax"},
                    {"Taxable Sales Value", overview.getTaxableSalesValue(), "Sales value before tax"},
                    {"Total Discounts Given", overview.getDiscountTotal(), "Discounts applied"},
                    {"Total Output Tax Collected", overview.getOutputTaxTotal(), "GST collected"},
                    {"Total Refunds Disbursed", overview.getTotalRefunds(), "Refunds paid on returns"},
                    {"Additional Exchange Collections", overview.getAdditionalExchangesReceived(), "Top-up on exchanges"},
                    {"Transaction-Period Net Billing Activity", overview.getNetBillingValue(), "Gross - Refunds + Exchange Additions"},
                    {"Immediate Cash/UPI Collections", overview.getActualCollections(), "Collections at checkout"},
                    {"Outstanding Due Amount", overview.getOutstandingDueAmount(), "Unpaid credit balance"},
                    {"Average Order Value (AOV)", overview.getAverageInvoiceValue(), "Gross Billing / Invoices"}
            };

            for (Object[] rowData : metrics) {
                Row row = sheet1.createRow(r++);
                Cell c0 = row.createCell(0);
                c0.setCellValue(ReportExcelExporter.sanitize((String) rowData[0]));
                c0.setCellStyle(styles.stringStyle);

                Cell c1 = row.createCell(1);
                if (rowData[1] instanceof Long count) {
                    c1.setCellValue(count);
                    c1.setCellStyle(styles.integerStyle);
                } else if (rowData[1] instanceof BigDecimal bd) {
                    c1.setCellValue(bd.doubleValue());
                    c1.setCellStyle(styles.currencyStyle);
                }

                Cell c2 = row.createCell(2);
                c2.setCellValue(ReportExcelExporter.sanitize((String) rowData[2]));
                c2.setCellStyle(styles.stringStyle);
            }
            sheet1.createFreezePane(0, 4);
            excelExporter.autoSizeColumns(sheet1, 3);

            // Sheet 2: Daily Sales Trend
            Sheet sheet2 = workbook.createSheet("Daily Trend");
            int r2 = excelExporter.writeReportHeader(sheet2, styles, shopName, "Daily Sales Trend", period, null);
            Row hRow2 = sheet2.createRow(r2++);
            String[] h2 = {"Date (IST)", "Invoices", "Gross Billing (₹)", "Actual Collections (₹)", "Taxable Amount (₹)", "Tax (₹)"};
            for (int i = 0; i < h2.length; i++) {
                Cell cell = hRow2.createCell(i);
                cell.setCellValue(h2[i]);
                cell.setCellStyle(styles.headerStyle);
            }
            for (SalesTrendItemDto t : trendList) {
                Row row = sheet2.createRow(r2++);
                row.createCell(0).setCellValue(ReportExcelExporter.sanitize(t.getPeriodBucket()));
                row.getCell(0).setCellStyle(styles.dateStyle);

                row.createCell(1).setCellValue(t.getInvoiceCount());
                row.getCell(1).setCellStyle(styles.integerStyle);

                row.createCell(2).setCellValue(t.getGrossBilling() != null ? t.getGrossBilling().doubleValue() : 0.0);
                row.getCell(2).setCellStyle(styles.currencyStyle);

                row.createCell(3).setCellValue(t.getPaidAmount() != null ? t.getPaidAmount().doubleValue() : 0.0);
                row.getCell(3).setCellStyle(styles.currencyStyle);

                row.createCell(4).setCellValue(t.getTaxableAmount() != null ? t.getTaxableAmount().doubleValue() : 0.0);
                row.getCell(4).setCellStyle(styles.currencyStyle);

                row.createCell(5).setCellValue(t.getTaxAmount() != null ? t.getTaxAmount().doubleValue() : 0.0);
                row.getCell(5).setCellStyle(styles.currencyStyle);
            }
            sheet2.createFreezePane(0, 4);
            excelExporter.autoSizeColumns(sheet2, 6);

            // Sheet 3: Hourly Rush
            Sheet sheet3 = workbook.createSheet("Hourly Rush");
            int r3 = excelExporter.writeReportHeader(sheet3, styles, shopName, "Hourly Rush Hours (09:00 - 22:00 IST)", period, null);
            Row hRow3 = sheet3.createRow(r3++);
            String[] h3 = {"Time Slot (IST)", "Hour of Day", "Invoices Count", "Billed Amount (₹)"};
            for (int i = 0; i < h3.length; i++) {
                Cell cell = hRow3.createCell(i);
                cell.setCellValue(h3[i]);
                cell.setCellStyle(styles.headerStyle);
            }
            for (HourlyRushItemDto h : rushList) {
                Row row = sheet3.createRow(r3++);
                row.createCell(0).setCellValue(ReportExcelExporter.sanitize(h.getTimeSlotLabel()));
                row.getCell(0).setCellStyle(styles.stringStyle);

                row.createCell(1).setCellValue(h.getHourOfDay());
                row.getCell(1).setCellStyle(styles.integerStyle);

                row.createCell(2).setCellValue(h.getInvoiceCount());
                row.getCell(2).setCellStyle(styles.integerStyle);

                row.createCell(3).setCellValue(h.getBillingAmount() != null ? h.getBillingAmount().doubleValue() : 0.0);
                row.getCell(3).setCellStyle(styles.currencyStyle);
            }
            sheet3.createFreezePane(0, 4);
            excelExporter.autoSizeColumns(sheet3, 4);

            return excelExporter.toByteArray(workbook);
        } catch (Exception e) {
            log.error("Failed to export sales excel", e);
            throw new RuntimeException("Could not generate Sales Excel export", e);
        }
    }

    public byte[] exportSalesPdf(String tenantId, Instant start, Instant end, UserPrincipal principal) {
        return exportSalesPdf(tenantId, start, end, null, principal);
    }

    public byte[] exportSalesPdf(String tenantId, Instant start, Instant end, Long locationId, UserPrincipal principal) {
        securityEvaluator.validateExportAccess(tenantId, principal, "SALES");
        Long effectiveLocationId = resolveStaffExportLocation(tenantId, locationId, principal);
        String shopName = getShopName(tenantId);
        String period = formatPeriod(start, end);

        SalesOverviewDto overview = effectiveLocationId != null
                ? analyticsService.generateSalesOverview(tenantId, start, end, effectiveLocationId)
                : analyticsService.generateSalesOverview(tenantId, start, end);
        List<SalesTrendItemDto> trendList = analyticsService.generateSalesTrend(tenantId, start, end);

        Document doc = new Document(PageSize.A4, 36f, 36f, 36f, 36f);
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            PdfWriter writer = PdfWriter.getInstance(doc, baos);
            writer.setPageEvent(new ReportPdfExporter.PdfHeaderFooter(shopName, "Sales Overview", pdfExporter));
            doc.open();

            pdfExporter.addReportTitle(doc, shopName, "Sales Overview Report", period,
                    "COGS and Profit are not tracked in the current database schema. Net Billing reflects Transaction-Period Net Billing Activity.");

            // Summary Metrics Cards
            Map<String, String> summary = new LinkedHashMap<>();
            summary.put("Total Invoices", String.valueOf(overview.getTotalInvoices()));
            summary.put("Gross Billing", formatInr(overview.getGrossBillingAmount()));
            summary.put("Net Billing Activity", formatInr(overview.getNetBillingValue()));
            summary.put("Collections", formatInr(overview.getActualCollections()));
            summary.put("Tax Collected", formatInr(overview.getOutputTaxTotal()));
            summary.put("Discounts", formatInr(overview.getDiscountTotal()));
            summary.put("Refunds Disbursed", formatInr(overview.getTotalRefunds()));
            summary.put("Avg Order Value", formatInr(overview.getAverageInvoiceValue()));
            pdfExporter.addSummaryMetrics(doc, summary);

            // Table of Daily Sales Trend
            Paragraph pTrend = new Paragraph("Daily Sales Breakdown",
                    pdfExporter.getFont(11, com.lowagie.text.Font.BOLD, new Color(30, 41, 59)));
            pTrend.setSpacingBefore(8f);
            pTrend.setSpacingAfter(6f);
            doc.add(pTrend);

            PdfPTable table = new PdfPTable(6);
            table.setWidthPercentage(100f);
            table.setHeaderRows(1);
            table.setWidths(new float[]{2.5f, 1.5f, 2.5f, 2.5f, 2.5f, 2.0f});

            table.addCell(pdfExporter.createHeaderCell("Date (IST)"));
            table.addCell(pdfExporter.createHeaderCell("Invoices"));
            table.addCell(pdfExporter.createHeaderCell("Gross Billing (₹)"));
            table.addCell(pdfExporter.createHeaderCell("Collections (₹)"));
            table.addCell(pdfExporter.createHeaderCell("Taxable (₹)"));
            table.addCell(pdfExporter.createHeaderCell("Tax (₹)"));

            boolean even = false;
            for (SalesTrendItemDto t : trendList) {
                table.addCell(pdfExporter.createDataCell(t.getPeriodBucket(), Element.ALIGN_CENTER, even));
                table.addCell(pdfExporter.createDataCell(String.valueOf(t.getInvoiceCount()), Element.ALIGN_RIGHT, even));
                table.addCell(pdfExporter.createDataCell(formatInr(t.getGrossBilling()), Element.ALIGN_RIGHT, even));
                table.addCell(pdfExporter.createDataCell(formatInr(t.getPaidAmount()), Element.ALIGN_RIGHT, even));
                table.addCell(pdfExporter.createDataCell(formatInr(t.getTaxableAmount()), Element.ALIGN_RIGHT, even));
                table.addCell(pdfExporter.createDataCell(formatInr(t.getTaxAmount()), Element.ALIGN_RIGHT, even));
                even = !even;
            }

            // Totals Row
            table.addCell(pdfExporter.createTotalCell("Total", Element.ALIGN_LEFT));
            table.addCell(pdfExporter.createTotalCell(String.valueOf(overview.getTotalInvoices()), Element.ALIGN_RIGHT));
            table.addCell(pdfExporter.createTotalCell(formatInr(overview.getGrossBillingAmount()), Element.ALIGN_RIGHT));
            table.addCell(pdfExporter.createTotalCell(formatInr(overview.getActualCollections()), Element.ALIGN_RIGHT));
            table.addCell(pdfExporter.createTotalCell(formatInr(overview.getTaxableSalesValue()), Element.ALIGN_RIGHT));
            table.addCell(pdfExporter.createTotalCell(formatInr(overview.getOutputTaxTotal()), Element.ALIGN_RIGHT));

            doc.add(table);
            doc.close();
            return baos.toByteArray();
        } catch (Exception e) {
            log.error("Failed to export sales PDF", e);
            throw new RuntimeException("Could not generate Sales PDF export", e);
        }
    }

    // =========================================================================
    // 2. PRODUCT, CATEGORY & BRAND EXPORTS (Excel & PDF)
    // =========================================================================

    public byte[] exportProductsExcel(String tenantId, Instant start, Instant end, UserPrincipal principal) {
        securityEvaluator.validateExportAccess(tenantId, principal, "PRODUCTS");
        String shopName = getShopName(tenantId);
        String period = formatPeriod(start, end);

        List<ProductSalesDto> productList = analyticsService.generateProductSales(tenantId, start, end, PageRequest.of(0, 1000)).getContent();
        List<CategorySalesProjection> catProjections = saleItemRepository.aggregateCategorySales(tenantId, start, end);
        List<BrandSalesProjection> brandProjections = saleItemRepository.aggregateBrandSales(tenantId, start, end);

        try (Workbook workbook = new XSSFWorkbook()) {
            Styles styles = excelExporter.createStyles(workbook);

            // Sheet 1: Product Sales
            Sheet sheet1 = workbook.createSheet("Product Sales");
            int r1 = excelExporter.writeReportHeader(sheet1, styles, shopName, "Product Sales Performance", period,
                    "COGS and Profit margins are not calculated due to schema data restrictions.");

            Row hRow1 = sheet1.createRow(r1++);
            String[] h1 = {"Article Number", "Product Name", "Category", "Units Sold", "Gross Revenue (₹)"};
            for (int i = 0; i < h1.length; i++) {
                Cell cell = hRow1.createCell(i);
                cell.setCellValue(h1[i]);
                cell.setCellStyle(styles.headerStyle);
            }

            for (ProductSalesDto p : productList) {
                Row row = sheet1.createRow(r1++);
                row.createCell(0).setCellValue(ReportExcelExporter.sanitize(p.getArticleNumber()));
                row.getCell(0).setCellStyle(styles.stringStyle);

                row.createCell(1).setCellValue(ReportExcelExporter.sanitize(p.getProductName()));
                row.getCell(1).setCellStyle(styles.stringStyle);

                row.createCell(2).setCellValue(ReportExcelExporter.sanitize(p.getCategoryName()));
                row.getCell(2).setCellStyle(styles.stringStyle);

                row.createCell(3).setCellValue(p.getUnitsSold());
                row.getCell(3).setCellStyle(styles.integerStyle);

                row.createCell(4).setCellValue(p.getGrossSalesAmount().doubleValue());
                row.getCell(4).setCellStyle(styles.currencyStyle);
            }
            sheet1.createFreezePane(0, 4);
            excelExporter.autoSizeColumns(sheet1, 5);

            // Sheet 2: Category Breakdown
            Sheet sheet2 = workbook.createSheet("Category Breakdown");
            int r2 = excelExporter.writeReportHeader(sheet2, styles, shopName, "Category Performance", period, null);
            Row hRow2 = sheet2.createRow(r2++);
            String[] h2 = {"Category Name", "Units Sold", "Gross Sales Amount (₹)", "Invoices Count"};
            for (int i = 0; i < h2.length; i++) {
                Cell cell = hRow2.createCell(i);
                cell.setCellValue(h2[i]);
                cell.setCellStyle(styles.headerStyle);
            }
            for (CategorySalesProjection c : catProjections) {
                Row row = sheet2.createRow(r2++);
                row.createCell(0).setCellValue(ReportExcelExporter.sanitize(c.getCategoryName()));
                row.getCell(0).setCellStyle(styles.stringStyle);

                row.createCell(1).setCellValue(c.getUnitsSold() != null ? c.getUnitsSold() : 0L);
                row.getCell(1).setCellStyle(styles.integerStyle);

                row.createCell(2).setCellValue(c.getGrossSalesAmount() != null ? c.getGrossSalesAmount().doubleValue() : 0.0);
                row.getCell(2).setCellStyle(styles.currencyStyle);

                row.createCell(3).setCellValue(c.getInvoiceCount() != null ? c.getInvoiceCount() : 0L);
                row.getCell(3).setCellStyle(styles.integerStyle);
            }
            sheet2.createFreezePane(0, 4);
            excelExporter.autoSizeColumns(sheet2, 4);

            // Sheet 3: Brand Breakdown
            Sheet sheet3 = workbook.createSheet("Brand Breakdown");
            int r3 = excelExporter.writeReportHeader(sheet3, styles, shopName, "Brand Performance", period, null);
            Row hRow3 = sheet3.createRow(r3++);
            String[] h3 = {"Brand Name", "Units Sold", "Gross Sales Amount (₹)", "Invoices Count"};
            for (int i = 0; i < h3.length; i++) {
                Cell cell = hRow3.createCell(i);
                cell.setCellValue(h3[i]);
                cell.setCellStyle(styles.headerStyle);
            }
            for (BrandSalesProjection b : brandProjections) {
                Row row = sheet3.createRow(r3++);
                row.createCell(0).setCellValue(ReportExcelExporter.sanitize(b.getBrandName()));
                row.getCell(0).setCellStyle(styles.stringStyle);

                row.createCell(1).setCellValue(b.getUnitsSold() != null ? b.getUnitsSold() : 0L);
                row.getCell(1).setCellStyle(styles.integerStyle);

                row.createCell(2).setCellValue(b.getGrossSalesAmount() != null ? b.getGrossSalesAmount().doubleValue() : 0.0);
                row.getCell(2).setCellStyle(styles.currencyStyle);

                row.createCell(3).setCellValue(b.getInvoiceCount() != null ? b.getInvoiceCount() : 0L);
                row.getCell(3).setCellStyle(styles.integerStyle);
            }
            sheet3.createFreezePane(0, 4);
            excelExporter.autoSizeColumns(sheet3, 4);

            return excelExporter.toByteArray(workbook);
        } catch (Exception e) {
            log.error("Failed to export product excel", e);
            throw new RuntimeException("Could not generate Product Excel export", e);
        }
    }

    public byte[] exportProductsPdf(String tenantId, Instant start, Instant end, UserPrincipal principal) {
        securityEvaluator.validateExportAccess(tenantId, principal, "PRODUCTS");
        String shopName = getShopName(tenantId);
        String period = formatPeriod(start, end);

        List<ProductSalesDto> productList = analyticsService.generateProductSales(tenantId, start, end, PageRequest.of(0, 200)).getContent();

        Document doc = new Document(PageSize.A4, 36f, 36f, 36f, 36f);
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            PdfWriter writer = PdfWriter.getInstance(doc, baos);
            writer.setPageEvent(new ReportPdfExporter.PdfHeaderFooter(shopName, "Product Performance", pdfExporter));
            doc.open();

            pdfExporter.addReportTitle(doc, shopName, "Product Sales Performance Report", period,
                    "COGS and Profit are not tracked in the current database schema.");

            PdfPTable table = new PdfPTable(5);
            table.setWidthPercentage(100f);
            table.setHeaderRows(1);
            table.setWidths(new float[]{2.5f, 4.0f, 2.5f, 1.8f, 2.5f});

            table.addCell(pdfExporter.createHeaderCell("Article Number"));
            table.addCell(pdfExporter.createHeaderCell("Product Name"));
            table.addCell(pdfExporter.createHeaderCell("Category"));
            table.addCell(pdfExporter.createHeaderCell("Units Sold"));
            table.addCell(pdfExporter.createHeaderCell("Gross Revenue (₹)"));

            boolean even = false;
            for (ProductSalesDto p : productList) {
                table.addCell(pdfExporter.createDataCell(p.getArticleNumber(), Element.ALIGN_CENTER, even));
                table.addCell(pdfExporter.createDataCell(p.getProductName(), Element.ALIGN_LEFT, even));
                table.addCell(pdfExporter.createDataCell(p.getCategoryName(), Element.ALIGN_LEFT, even));
                table.addCell(pdfExporter.createDataCell(String.valueOf(p.getUnitsSold()), Element.ALIGN_RIGHT, even));
                table.addCell(pdfExporter.createDataCell(formatInr(p.getGrossSalesAmount()), Element.ALIGN_RIGHT, even));
                even = !even;
            }

            doc.add(table);
            doc.close();
            return baos.toByteArray();
        } catch (Exception e) {
            log.error("Failed to export products PDF", e);
            throw new RuntimeException("Could not generate Products PDF export", e);
        }
    }

    // =========================================================================
    // 3. INVENTORY SUMMARY EXPORTS (Excel & PDF)
    // =========================================================================

    public byte[] exportInventoryExcel(String tenantId, UserPrincipal principal) {
        return exportInventoryExcel(tenantId, null, principal);
    }

    public byte[] exportInventoryExcel(String tenantId, Long locationId, UserPrincipal principal) {
        securityEvaluator.validateExportAccess(tenantId, principal, "INVENTORY");
        Long effectiveLocationId = resolveStaffExportLocation(tenantId, locationId, principal);
        String shopName = getShopName(tenantId);

        InventorySummaryDto summary = effectiveLocationId != null
                ? analyticsService.generateInventorySummary(tenantId, effectiveLocationId)
                : analyticsService.generateInventorySummary(tenantId);
        List<Inventory> lowStockList = effectiveLocationId != null
                ? inventoryRepository.findLowStockByLocation(tenantId, effectiveLocationId, 5)
                : inventoryRepository.findLowStock(tenantId, 5);

        try (Workbook workbook = new XSSFWorkbook()) {
            Styles styles = excelExporter.createStyles(workbook);

            // Sheet 1: Overview & Valuation
            Sheet sheet1 = workbook.createSheet("Inventory Overview");
            int r1 = excelExporter.writeReportHeader(sheet1, styles, shopName, "Inventory Summary & Valuation", "Current Stock",
                    "Unit cost_price is not tracked in the database schema. Historical or cost valuation is unsupported. Retail and MRP valuations are shown.");

            Row hRow1 = sheet1.createRow(r1++);
            String[] h1 = {"Inventory Metric", "Value", "Valuation Basis"};
            for (int i = 0; i < h1.length; i++) {
                Cell cell = hRow1.createCell(i);
                cell.setCellValue(h1[i]);
                cell.setCellStyle(styles.headerStyle);
            }

            Object[][] metrics = {
                    {"Total Active Variants", summary.getTotalVariantsCount(), "SKU count"},
                    {"Total Physical Units In Stock", summary.getTotalPhysicalUnits(), "Quantity on hand"},
                    {"Low Stock Variants Count", summary.getLowStockVariantsCount(), "Quantity <= 5"},
                    {"Out of Stock Variants Count", summary.getOutOfStockVariantsCount(), "Quantity = 0"},
                    {"Retail Stock Valuation (Selling Price)", summary.getRetailValuationSellingPriceBasis(), "SUM(quantity * selling_price)"},
                    {"MRP Stock Valuation", summary.getMrpValuation(), "SUM(quantity * mrp)"}
            };

            for (Object[] rowData : metrics) {
                Row row = sheet1.createRow(r1++);
                row.createCell(0).setCellValue(ReportExcelExporter.sanitize((String) rowData[0]));
                row.getCell(0).setCellStyle(styles.stringStyle);

                Cell c1 = row.createCell(1);
                if (rowData[1] instanceof Long cnt) {
                    c1.setCellValue(cnt);
                    c1.setCellStyle(styles.integerStyle);
                } else if (rowData[1] instanceof BigDecimal bd) {
                    c1.setCellValue(bd.doubleValue());
                    c1.setCellStyle(styles.currencyStyle);
                }

                row.createCell(2).setCellValue(ReportExcelExporter.sanitize((String) rowData[2]));
                row.getCell(2).setCellStyle(styles.stringStyle);
            }
            sheet1.createFreezePane(0, 4);
            excelExporter.autoSizeColumns(sheet1, 3);

            // Sheet 2: Low Stock Alerts
            Sheet sheet2 = workbook.createSheet("Low Stock Alerts");
            int r2 = excelExporter.writeReportHeader(sheet2, styles, shopName, "Low Stock Alert Items (Threshold <= 5)", "Current Stock", null);
            Row hRow2 = sheet2.createRow(r2++);
            String[] h2 = {"SKU", "Article Number", "Product Name", "Available Stock", "Low Stock Threshold", "Severity"};
            for (int i = 0; i < h2.length; i++) {
                Cell cell = hRow2.createCell(i);
                cell.setCellValue(h2[i]);
                cell.setCellStyle(styles.headerStyle);
            }

            for (Inventory inv : lowStockList) {
                Row row = sheet2.createRow(r2++);
                String sku = inv.getVariant() != null ? inv.getVariant().getSku() : "-";
                String art = (inv.getVariant() != null && inv.getVariant().getProduct() != null) ? inv.getVariant().getProduct().getArticleNumber() : "-";
                String name = (inv.getVariant() != null && inv.getVariant().getProduct() != null) ? inv.getVariant().getProduct().getName() : "-";
                String severity = inv.getQuantity() == 0 ? "CRITICAL (0 STOCK)" : "WARNING (LOW)";

                row.createCell(0).setCellValue(ReportExcelExporter.sanitize(sku));
                row.getCell(0).setCellStyle(styles.stringStyle);

                row.createCell(1).setCellValue(ReportExcelExporter.sanitize(art));
                row.getCell(1).setCellStyle(styles.stringStyle);

                row.createCell(2).setCellValue(ReportExcelExporter.sanitize(name));
                row.getCell(2).setCellStyle(styles.stringStyle);

                row.createCell(3).setCellValue(inv.getQuantity());
                row.getCell(3).setCellStyle(styles.integerStyle);

                row.createCell(4).setCellValue(inv.getLowStockThreshold() != null ? inv.getLowStockThreshold() : 5);
                row.getCell(4).setCellStyle(styles.integerStyle);

                row.createCell(5).setCellValue(ReportExcelExporter.sanitize(severity));
                row.getCell(5).setCellStyle(styles.stringStyle);
            }
            sheet2.createFreezePane(0, 4);
            excelExporter.autoSizeColumns(sheet2, 6);

            return excelExporter.toByteArray(workbook);
        } catch (Exception e) {
            log.error("Failed to export inventory excel", e);
            throw new RuntimeException("Could not generate Inventory Excel export", e);
        }
    }

    public byte[] exportInventoryPdf(String tenantId, UserPrincipal principal) {
        return exportInventoryPdf(tenantId, null, principal);
    }

    public byte[] exportInventoryPdf(String tenantId, Long locationId, UserPrincipal principal) {
        securityEvaluator.validateExportAccess(tenantId, principal, "INVENTORY");
        Long effectiveLocationId = resolveStaffExportLocation(tenantId, locationId, principal);
        String shopName = getShopName(tenantId);

        InventorySummaryDto summary = effectiveLocationId != null
                ? analyticsService.generateInventorySummary(tenantId, effectiveLocationId)
                : analyticsService.generateInventorySummary(tenantId);
        List<Inventory> lowStockList = effectiveLocationId != null
                ? inventoryRepository.findLowStockByLocation(tenantId, effectiveLocationId, 5)
                : inventoryRepository.findLowStock(tenantId, 5);

        Document doc = new Document(PageSize.A4, 36f, 36f, 36f, 36f);
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            PdfWriter writer = PdfWriter.getInstance(doc, baos);
            writer.setPageEvent(new ReportPdfExporter.PdfHeaderFooter(shopName, "Inventory Summary", pdfExporter));
            doc.open();

            pdfExporter.addReportTitle(doc, shopName, "Inventory Summary & Valuation Report", "Current Stock",
                    "Unit cost_price is not tracked in the database schema. Historical or cost valuation is unsupported.");

            Map<String, String> summaryMap = new LinkedHashMap<>();
            summaryMap.put("Active Variants", String.valueOf(summary.getTotalVariantsCount()));
            summaryMap.put("Physical Units", String.valueOf(summary.getTotalPhysicalUnits()));
            summaryMap.put("Low Stock Count", String.valueOf(summary.getLowStockVariantsCount()));
            summaryMap.put("Out of Stock", String.valueOf(summary.getOutOfStockVariantsCount()));
            summaryMap.put("Retail Valuation", formatInr(summary.getRetailValuationSellingPriceBasis()));
            summaryMap.put("MRP Valuation", formatInr(summary.getMrpValuation()));
            pdfExporter.addSummaryMetrics(doc, summaryMap);

            Paragraph pAlerts = new Paragraph("Low Stock & Depleted Stock Items",
                    pdfExporter.getFont(11, com.lowagie.text.Font.BOLD, new Color(30, 41, 59)));
            pAlerts.setSpacingBefore(10f);
            pAlerts.setSpacingAfter(6f);
            doc.add(pAlerts);

            PdfPTable table = new PdfPTable(5);
            table.setWidthPercentage(100f);
            table.setHeaderRows(1);
            table.setWidths(new float[]{2.5f, 2.5f, 4.0f, 1.8f, 2.2f});

            table.addCell(pdfExporter.createHeaderCell("SKU"));
            table.addCell(pdfExporter.createHeaderCell("Article Number"));
            table.addCell(pdfExporter.createHeaderCell("Product Name"));
            table.addCell(pdfExporter.createHeaderCell("Stock"));
            table.addCell(pdfExporter.createHeaderCell("Severity"));

            boolean even = false;
            for (Inventory inv : lowStockList) {
                String sku = inv.getVariant() != null ? inv.getVariant().getSku() : "-";
                String art = (inv.getVariant() != null && inv.getVariant().getProduct() != null) ? inv.getVariant().getProduct().getArticleNumber() : "-";
                String name = (inv.getVariant() != null && inv.getVariant().getProduct() != null) ? inv.getVariant().getProduct().getName() : "-";
                String severity = inv.getQuantity() == 0 ? "0 (OUT OF STOCK)" : "LOW (" + inv.getQuantity() + ")";

                table.addCell(pdfExporter.createDataCell(sku, Element.ALIGN_CENTER, even));
                table.addCell(pdfExporter.createDataCell(art, Element.ALIGN_CENTER, even));
                table.addCell(pdfExporter.createDataCell(name, Element.ALIGN_LEFT, even));
                table.addCell(pdfExporter.createDataCell(String.valueOf(inv.getQuantity()), Element.ALIGN_RIGHT, even));
                table.addCell(pdfExporter.createDataCell(severity, Element.ALIGN_CENTER, even));
                even = !even;
            }

            doc.add(table);
            doc.close();
            return baos.toByteArray();
        } catch (Exception e) {
            log.error("Failed to export inventory PDF", e);
            throw new RuntimeException("Could not generate Inventory PDF export", e);
        }
    }

    // =========================================================================
    // 4. CUSTOMER UDHARI AGING EXPORTS (Excel & PDF)
    // =========================================================================

    public byte[] exportUdhariExcel(String tenantId, UserPrincipal principal) {
        securityEvaluator.validateExportAccess(tenantId, principal, "UDHARI");
        String shopName = getShopName(tenantId);

        CustomerUdhariSummaryDto summary = analyticsService.generateCustomerUdhariSummary(tenantId);
        boolean isStaff = securityEvaluator.isStaff(principal);

        try (Workbook workbook = new XSSFWorkbook()) {
            Styles styles = excelExporter.createStyles(workbook);

            Sheet sheet = workbook.createSheet("Customer Aging");
            int r = excelExporter.writeReportHeader(sheet, styles, shopName, "Customer Udhari & Aging Report", "As of Today",
                    "Mathematical Identity Verified: B = D - A + U + Delta. Net Portfolio Balance = Sum(Current Balances).");

            // Tenant Summary Cards
            Row sRow1 = sheet.createRow(r++);
            sRow1.createCell(0).setCellValue("Gross Customer Receivables:");
            sRow1.getCell(0).setCellStyle(styles.boldTotalStringStyle);
            sRow1.createCell(1).setCellValue(summary.getTotalOutstandingBalance().doubleValue());
            sRow1.getCell(1).setCellStyle(styles.boldTotalCurrencyStyle);

            sRow1.createCell(2).setCellValue("Total Customer Advance Liabilities:");
            sRow1.getCell(2).setCellStyle(styles.boldTotalStringStyle);
            sRow1.createCell(3).setCellValue(summary.getTotalCustomerAdvance().doubleValue());
            sRow1.getCell(3).setCellStyle(styles.boldTotalCurrencyStyle);

            Row sRow2 = sheet.createRow(r++);
            sRow2.createCell(0).setCellValue("Net Portfolio Balance:");
            sRow2.getCell(0).setCellStyle(styles.boldTotalStringStyle);
            sRow2.createCell(1).setCellValue(summary.getNetPortfolioBalance().doubleValue());
            sRow2.getCell(1).setCellStyle(styles.boldTotalCurrencyStyle);

            sRow2.createCell(2).setCellValue("Total Reconciliation Discrepancy:");
            sRow2.getCell(2).setCellStyle(styles.boldTotalStringStyle);
            sRow2.createCell(3).setCellValue(summary.getTotalReconciliationDiscrepancy().doubleValue());
            sRow2.getCell(3).setCellStyle(styles.boldTotalCurrencyStyle);

            sheet.createRow(r++); // Spacer

            // Table Header
            Row hRow = sheet.createRow(r++);
            String[] headers = {
                    "Customer Name", "Contact", "Current Balance (₹)", "0-30 Days", "31-60 Days", "61-90 Days",
                    "> 90 Days", "Unallocated (₹)", "Advance Credit (₹)", "Discrepancy (₹)", "Last Payment Date"
            };
            for (int i = 0; i < headers.length; i++) {
                Cell cell = hRow.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(styles.headerStyle);
            }

            for (CustomerAgingDto c : summary.getTopDebtors()) {
                Row row = sheet.createRow(r++);
                String phone = securityEvaluator.maskPhoneNumberIfRestricted(c.getCustomerPhone(), principal);
                String lastPay = c.getLastPaymentDate() != null ? DATE_FORMATTER.format(c.getLastPaymentDate()) : "-";

                row.createCell(0).setCellValue(ReportExcelExporter.sanitize(c.getCustomerName()));
                row.getCell(0).setCellStyle(styles.stringStyle);

                row.createCell(1).setCellValue(ReportExcelExporter.sanitize(phone));
                row.getCell(1).setCellStyle(styles.stringStyle);

                row.createCell(2).setCellValue(c.getTotalOutstanding().doubleValue());
                row.getCell(2).setCellStyle(styles.currencyStyle);

                row.createCell(3).setCellValue(c.getCurrent0To30().doubleValue());
                row.getCell(3).setCellStyle(styles.currencyStyle);

                row.createCell(4).setCellValue(c.getDays31To60().doubleValue());
                row.getCell(4).setCellStyle(styles.currencyStyle);

                row.createCell(5).setCellValue(c.getDays61To90().doubleValue());
                row.getCell(5).setCellStyle(styles.currencyStyle);

                row.createCell(6).setCellValue(c.getDaysOver90().doubleValue());
                row.getCell(6).setCellStyle(styles.currencyStyle);

                row.createCell(7).setCellValue(c.getUnallocatedBalance().doubleValue());
                row.getCell(7).setCellStyle(styles.currencyStyle);

                row.createCell(8).setCellValue(c.getUnappliedAdvance().doubleValue());
                row.getCell(8).setCellStyle(styles.currencyStyle);

                row.createCell(9).setCellValue(c.getReconciliationDiscrepancy().doubleValue());
                row.getCell(9).setCellStyle(styles.currencyStyle);

                row.createCell(10).setCellValue(ReportExcelExporter.sanitize(lastPay));
                row.getCell(10).setCellStyle(styles.dateStyle);
            }

            sheet.createFreezePane(0, 8);
            excelExporter.autoSizeColumns(sheet, 11);

            return excelExporter.toByteArray(workbook);
        } catch (Exception e) {
            log.error("Failed to export customer udhari excel", e);
            throw new RuntimeException("Could not generate Customer Udhari Excel export", e);
        }
    }

    public byte[] exportUdhariPdf(String tenantId, UserPrincipal principal) {
        securityEvaluator.validateExportAccess(tenantId, principal, "UDHARI");
        String shopName = getShopName(tenantId);

        CustomerUdhariSummaryDto summary = analyticsService.generateCustomerUdhariSummary(tenantId);

        Document doc = new Document(PageSize.A4.rotate(), 28f, 28f, 28f, 28f); // Landscape for 10 columns
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            PdfWriter writer = PdfWriter.getInstance(doc, baos);
            writer.setPageEvent(new ReportPdfExporter.PdfHeaderFooter(shopName, "Customer Udhari & Aging", pdfExporter));
            doc.open();

            pdfExporter.addReportTitle(doc, shopName, "Customer Udhari & Aging Analysis Report", "As of Today",
                    "Mathematical Identity Verified: B = D - A + U + Delta. Net Portfolio Balance = Sum(Current Balances).");

            Map<String, String> summaryMap = new LinkedHashMap<>();
            summaryMap.put("Gross Receivables", formatInr(summary.getTotalOutstandingBalance()));
            summaryMap.put("Advance Liabilities", formatInr(summary.getTotalCustomerAdvance()));
            summaryMap.put("Net Portfolio Balance", formatInr(summary.getNetPortfolioBalance()));
            summaryMap.put("Total Discrepancy", formatInr(summary.getTotalReconciliationDiscrepancy()));
            pdfExporter.addSummaryMetrics(doc, summaryMap);

            PdfPTable table = new PdfPTable(10);
            table.setWidthPercentage(100f);
            table.setHeaderRows(1);
            table.setWidths(new float[]{2.5f, 2.0f, 2.0f, 1.8f, 1.8f, 1.8f, 1.8f, 1.8f, 1.8f, 2.0f});

            table.addCell(pdfExporter.createHeaderCell("Customer Name"));
            table.addCell(pdfExporter.createHeaderCell("Contact"));
            table.addCell(pdfExporter.createHeaderCell("Balance (₹)"));
            table.addCell(pdfExporter.createHeaderCell("0-30 D"));
            table.addCell(pdfExporter.createHeaderCell("31-60 D"));
            table.addCell(pdfExporter.createHeaderCell("61-90 D"));
            table.addCell(pdfExporter.createHeaderCell("> 90 D"));
            table.addCell(pdfExporter.createHeaderCell("Advance"));
            table.addCell(pdfExporter.createHeaderCell("Discrepancy"));
            table.addCell(pdfExporter.createHeaderCell("Last Payment"));

            boolean even = false;
            for (CustomerAgingDto c : summary.getTopDebtors()) {
                String phone = securityEvaluator.maskPhoneNumberIfRestricted(c.getCustomerPhone(), principal);
                String lastPay = c.getLastPaymentDate() != null ? DATE_FORMATTER.format(c.getLastPaymentDate()) : "-";

                table.addCell(pdfExporter.createDataCell(c.getCustomerName(), Element.ALIGN_LEFT, even));
                table.addCell(pdfExporter.createDataCell(phone, Element.ALIGN_CENTER, even));
                table.addCell(pdfExporter.createDataCell(formatInr(c.getTotalOutstanding()), Element.ALIGN_RIGHT, even));
                table.addCell(pdfExporter.createDataCell(formatInr(c.getCurrent0To30()), Element.ALIGN_RIGHT, even));
                table.addCell(pdfExporter.createDataCell(formatInr(c.getDays31To60()), Element.ALIGN_RIGHT, even));
                table.addCell(pdfExporter.createDataCell(formatInr(c.getDays61To90()), Element.ALIGN_RIGHT, even));
                table.addCell(pdfExporter.createDataCell(formatInr(c.getDaysOver90()), Element.ALIGN_RIGHT, even));
                table.addCell(pdfExporter.createDataCell(formatInr(c.getUnappliedAdvance()), Element.ALIGN_RIGHT, even));
                table.addCell(pdfExporter.createDataCell(formatInr(c.getReconciliationDiscrepancy()), Element.ALIGN_RIGHT, even));
                table.addCell(pdfExporter.createDataCell(lastPay, Element.ALIGN_CENTER, even));
                even = !even;
            }

            doc.add(table);
            doc.close();
            return baos.toByteArray();
        } catch (Exception e) {
            log.error("Failed to export customer udhari PDF", e);
            throw new RuntimeException("Could not generate Customer Udhari PDF export", e);
        }
    }

    // =========================================================================
    // 5. REGISTER EOD EXPORTS (Excel & PDF)
    // =========================================================================

    public byte[] exportRegisterEodExcel(String tenantId, Instant start, Instant end, UserPrincipal principal) {
        return exportRegisterEodExcel(tenantId, start, end, null, principal);
    }

    public byte[] exportRegisterEodExcel(String tenantId, Instant start, Instant end, Long locationId, UserPrincipal principal) {
        securityEvaluator.validateExportAccess(tenantId, principal, "REGISTER_EOD");
        Long effectiveLocationId = resolveStaffExportLocation(tenantId, locationId, principal);
        String shopName = getShopName(tenantId);
        String period = formatPeriod(start, end);

        RegisterEodDto eod = effectiveLocationId != null
                ? analyticsService.generateRegisterEod(tenantId, start, end, effectiveLocationId, principal)
                : analyticsService.generateRegisterEod(tenantId, start, end, principal);

        try (Workbook workbook = new XSSFWorkbook()) {
            Styles styles = excelExporter.createStyles(workbook);

            Sheet sheet = workbook.createSheet("Register EOD");
            int r = excelExporter.writeReportHeader(sheet, styles, shopName, "Register EOD & Cashier Collections", period,
                    eod.getCashDrawerNotice());

            // Summary Table
            Row hRow = sheet.createRow(r++);
            String[] headers = {"Payment Method", "POS Sales (₹)", "Udhari Settlements (₹)", "Exchange Additions (₹)", "Refunds Disbursed (₹)", "Net Recorded Movement (₹)", "Transactions"};
            for (int i = 0; i < headers.length; i++) {
                Cell cell = hRow.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(styles.headerStyle);
            }

            for (RegisterEodDto.TenderCollectionSummary t : eod.getTenders()) {
                Row row = sheet.createRow(r++);
                row.createCell(0).setCellValue(ReportExcelExporter.sanitize(t.getPaymentMethod()));
                row.getCell(0).setCellStyle(styles.stringStyle);

                row.createCell(1).setCellValue(t.getPosSaleAmount().doubleValue());
                row.getCell(1).setCellStyle(styles.currencyStyle);

                row.createCell(2).setCellValue(t.getUdhariSettlementAmount().doubleValue());
                row.getCell(2).setCellStyle(styles.currencyStyle);

                row.createCell(3).setCellValue(t.getExchangeAdditionAmount().doubleValue());
                row.getCell(3).setCellStyle(styles.currencyStyle);

                row.createCell(4).setCellValue(t.getRefundDisbursedAmount().doubleValue());
                row.getCell(4).setCellStyle(styles.currencyStyle);

                row.createCell(5).setCellValue(t.getNetRecordedMovement().doubleValue());
                row.getCell(5).setCellStyle(styles.currencyStyle);

                row.createCell(6).setCellValue(t.getTransactionCount());
                row.getCell(6).setCellStyle(styles.integerStyle);
            }

            // Totals and Net Cash Movement Row
            sheet.createRow(r++);
            Row totRow1 = sheet.createRow(r++);
            totRow1.createCell(0).setCellValue("Net Recorded Cash Movement:");
            totRow1.getCell(0).setCellStyle(styles.boldTotalStringStyle);
            totRow1.createCell(1).setCellValue(eod.getNetRecordedCashMovement().doubleValue());
            totRow1.getCell(1).setCellStyle(styles.boldTotalCurrencyStyle);

            Row totRow2 = sheet.createRow(r++);
            totRow2.createCell(0).setCellValue("Net UPI Settlement:");
            totRow2.getCell(0).setCellStyle(styles.boldTotalStringStyle);
            totRow2.createCell(1).setCellValue(eod.getNetUpiSettlement().doubleValue());
            totRow2.getCell(1).setCellStyle(styles.boldTotalCurrencyStyle);

            Row totRow3 = sheet.createRow(r++);
            totRow3.createCell(0).setCellValue("Net Total Collections:");
            totRow3.getCell(0).setCellStyle(styles.boldTotalStringStyle);
            totRow3.createCell(1).setCellValue(eod.getNetTotalCollections().doubleValue());
            totRow3.getCell(1).setCellStyle(styles.boldTotalCurrencyStyle);

            Row totRow4 = sheet.createRow(r++);
            totRow4.createCell(0).setCellValue("Recorded Return Merchandise Value:");
            totRow4.getCell(0).setCellStyle(styles.stringStyle);
            totRow4.createCell(1).setCellValue(eod.getTotalRecordedReturnAmount().doubleValue());
            totRow4.getCell(1).setCellStyle(styles.currencyStyle);

            sheet.createFreezePane(0, 5);
            excelExporter.autoSizeColumns(sheet, 7);

            return excelExporter.toByteArray(workbook);
        } catch (Exception e) {
            log.error("Failed to export Register EOD excel", e);
            throw new RuntimeException("Could not generate Register EOD Excel export", e);
        }
    }

    public byte[] exportRegisterEodPdf(String tenantId, Instant start, Instant end, UserPrincipal principal) {
        return exportRegisterEodPdf(tenantId, start, end, null, principal);
    }

    public byte[] exportRegisterEodPdf(String tenantId, Instant start, Instant end, Long locationId, UserPrincipal principal) {
        securityEvaluator.validateExportAccess(tenantId, principal, "REGISTER_EOD");
        Long effectiveLocationId = resolveStaffExportLocation(tenantId, locationId, principal);
        String shopName = getShopName(tenantId);
        String period = formatPeriod(start, end);

        RegisterEodDto eod = effectiveLocationId != null
                ? analyticsService.generateRegisterEod(tenantId, start, end, effectiveLocationId, principal)
                : analyticsService.generateRegisterEod(tenantId, start, end, principal);

        Document doc = new Document(PageSize.A4, 36f, 36f, 36f, 36f);
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            PdfWriter writer = PdfWriter.getInstance(doc, baos);
            writer.setPageEvent(new ReportPdfExporter.PdfHeaderFooter(shopName, "Register EOD Collections", pdfExporter));
            doc.open();

            pdfExporter.addReportTitle(doc, shopName, "Register EOD & Cashier Collection Report", period,
                    eod.getCashDrawerNotice());

            Map<String, String> summaryMap = new LinkedHashMap<>();
            summaryMap.put("Net Cash Movement", formatInr(eod.getNetRecordedCashMovement()));
            summaryMap.put("Net UPI Settlement", formatInr(eod.getNetUpiSettlement()));
            summaryMap.put("Total Collections", formatInr(eod.getNetTotalCollections()));
            summaryMap.put("Refunds Disbursed", formatInr(eod.getTotalRefundsDisbursed()));
            pdfExporter.addSummaryMetrics(doc, summaryMap);

            PdfPTable table = new PdfPTable(6);
            table.setWidthPercentage(100f);
            table.setHeaderRows(1);
            table.setWidths(new float[]{2.0f, 2.5f, 2.5f, 2.5f, 2.5f, 2.5f});

            table.addCell(pdfExporter.createHeaderCell("Tender"));
            table.addCell(pdfExporter.createHeaderCell("POS Sales (₹)"));
            table.addCell(pdfExporter.createHeaderCell("Udhari (₹)"));
            table.addCell(pdfExporter.createHeaderCell("Exchanges (₹)"));
            table.addCell(pdfExporter.createHeaderCell("Refunds (₹)"));
            table.addCell(pdfExporter.createHeaderCell("Net Movement (₹)"));

            boolean even = false;
            for (RegisterEodDto.TenderCollectionSummary t : eod.getTenders()) {
                table.addCell(pdfExporter.createDataCell(t.getPaymentMethod(), Element.ALIGN_CENTER, even));
                table.addCell(pdfExporter.createDataCell(formatInr(t.getPosSaleAmount()), Element.ALIGN_RIGHT, even));
                table.addCell(pdfExporter.createDataCell(formatInr(t.getUdhariSettlementAmount()), Element.ALIGN_RIGHT, even));
                table.addCell(pdfExporter.createDataCell(formatInr(t.getExchangeAdditionAmount()), Element.ALIGN_RIGHT, even));
                table.addCell(pdfExporter.createDataCell(formatInr(t.getRefundDisbursedAmount()), Element.ALIGN_RIGHT, even));
                table.addCell(pdfExporter.createDataCell(formatInr(t.getNetRecordedMovement()), Element.ALIGN_RIGHT, even));
                even = !even;
            }

            doc.add(table);
            doc.close();
            return baos.toByteArray();
        } catch (Exception e) {
            log.error("Failed to export Register EOD PDF", e);
            throw new RuntimeException("Could not generate Register EOD PDF export", e);
        }
    }

    // =========================================================================
    // 6. GST STATUTORY REPORTS EXPORTS (Excel & PDF)
    // =========================================================================

    public byte[] exportGstExcel(String tenantId, Instant start, Instant end, UserPrincipal principal) {
        securityEvaluator.validateExportAccess(tenantId, principal, "GST");
        String shopName = getShopName(tenantId);
        String period = formatPeriod(start, end);

        GstAnalyticsDto gst = analyticsService.generateGstAnalytics(tenantId, start, end);
        List<HsnSummaryDto> hsnList = gstReportService.generateHsnSummary(tenantId, start, end);

        try (Workbook workbook = new XSSFWorkbook()) {
            Styles styles = excelExporter.createStyles(workbook);

            // Sheet 1: GST Summary
            Sheet sheet1 = workbook.createSheet("GST Summary");
            String notice = gst.isGstRegistered()
                    ? "GSTIN: " + gst.getGstin() + " (" + gst.getRegistrationType() + ") | " + gst.getItcNotice()
                    : "Shop is not registered under GST. No statutory tax liability recorded.";
            int r1 = excelExporter.writeReportHeader(sheet1, styles, shopName, "GST Statutory Compliance Summary", period, notice);

            Row hRow1 = sheet1.createRow(r1++);
            String[] h1 = {"Tax Component", "Taxable Value (₹)", "Tax Amount (₹)", "Description"};
            for (int i = 0; i < h1.length; i++) {
                Cell cell = hRow1.createCell(i);
                cell.setCellValue(h1[i]);
                cell.setCellStyle(styles.headerStyle);
            }

            Object[][] rows = {
                    {"B2B Supplies", gst.getB2bTaxableValue(), gst.getB2bTaxAmount(), "Registered business sales"},
                    {"B2C Supplies", gst.getB2cTaxableValue(), gst.getB2cTaxAmount(), "Consumer retail sales"},
                    {"Total Sales Output Tax", gst.getTotalTaxableValue(), gst.getTotalOutputTax(), "Gross outward supply tax"},
                    {"CGST Total", null, gst.getTotalCgst(), "Central GST component"},
                    {"SGST Total", null, gst.getTotalSgst(), "State GST component"},
                    {"IGST Total", null, gst.getTotalIgst(), "Integrated GST component"},
                    {"Credit Notes / Returns Adjustment", gst.getTotalCreditNoteTaxable(), gst.getTotalCreditNoteTax(), "Output tax reduction"},
                    {"Net Output Tax Liability", null, gst.getNetOutputTaxLiability(), "Output Tax - Credit Note Tax"},
                    {"Eligible Input Tax Credit (ITC)", null, gst.getEligibleItc(), "ITC from purchase invoices"}
            };

            for (Object[] rowData : rows) {
                Row row = sheet1.createRow(r1++);
                row.createCell(0).setCellValue(ReportExcelExporter.sanitize((String) rowData[0]));
                row.getCell(0).setCellStyle(styles.stringStyle);

                Cell c1 = row.createCell(1);
                if (rowData[1] instanceof BigDecimal bd) {
                    c1.setCellValue(bd.doubleValue());
                    c1.setCellStyle(styles.currencyStyle);
                } else {
                    c1.setCellValue("-");
                    c1.setCellStyle(styles.stringStyle);
                }

                Cell c2 = row.createCell(2);
                if (rowData[2] instanceof BigDecimal bd) {
                    c2.setCellValue(bd.doubleValue());
                    c2.setCellStyle(styles.currencyStyle);
                } else {
                    c2.setCellValue("-");
                    c2.setCellStyle(styles.stringStyle);
                }

                row.createCell(3).setCellValue(ReportExcelExporter.sanitize((String) rowData[3]));
                row.getCell(3).setCellStyle(styles.stringStyle);
            }
            sheet1.createFreezePane(0, 4);
            excelExporter.autoSizeColumns(sheet1, 4);

            // Sheet 2: HSN Summary
            Sheet sheet2 = workbook.createSheet("HSN Breakdown");
            int r2 = excelExporter.writeReportHeader(sheet2, styles, shopName, "HSN / SAC Summary", period, null);
            Row hRow2 = sheet2.createRow(r2++);
            String[] h2 = {"HSN Code", "Description", "UQC", "Total Quantity", "Total Value (₹)", "Taxable Value (₹)", "CGST (₹)", "SGST (₹)", "IGST (₹)", "Total Tax (₹)"};
            for (int i = 0; i < h2.length; i++) {
                Cell cell = hRow2.createCell(i);
                cell.setCellValue(h2[i]);
                cell.setCellStyle(styles.headerStyle);
            }

            for (HsnSummaryDto hsn : hsnList) {
                Row row = sheet2.createRow(r2++);
                row.createCell(0).setCellValue(ReportExcelExporter.sanitize(hsn.getHsnCode()));
                row.getCell(0).setCellStyle(styles.stringStyle);

                row.createCell(1).setCellValue(ReportExcelExporter.sanitize(hsn.getDescription()));
                row.getCell(1).setCellStyle(styles.stringStyle);

                row.createCell(2).setCellValue(ReportExcelExporter.sanitize(hsn.getUqc()));
                row.getCell(2).setCellStyle(styles.stringStyle);

                row.createCell(3).setCellValue(hsn.getTotalQuantity());
                row.getCell(3).setCellStyle(styles.integerStyle);

                row.createCell(4).setCellValue(hsn.getTotalValue().doubleValue());
                row.getCell(4).setCellStyle(styles.currencyStyle);

                row.createCell(5).setCellValue(hsn.getTaxableValue().doubleValue());
                row.getCell(5).setCellStyle(styles.currencyStyle);

                row.createCell(6).setCellValue(hsn.getCgstAmount().doubleValue());
                row.getCell(6).setCellStyle(styles.currencyStyle);

                row.createCell(7).setCellValue(hsn.getSgstAmount().doubleValue());
                row.getCell(7).setCellStyle(styles.currencyStyle);

                row.createCell(8).setCellValue(hsn.getIgstAmount().doubleValue());
                row.getCell(8).setCellStyle(styles.currencyStyle);

                row.createCell(9).setCellValue(hsn.getTotalTax().doubleValue());
                row.getCell(9).setCellStyle(styles.currencyStyle);
            }
            sheet2.createFreezePane(0, 4);
            excelExporter.autoSizeColumns(sheet2, 10);

            return excelExporter.toByteArray(workbook);
        } catch (Exception e) {
            log.error("Failed to export GST excel", e);
            throw new RuntimeException("Could not generate GST Excel export", e);
        }
    }

    public byte[] exportGstPdf(String tenantId, Instant start, Instant end, UserPrincipal principal) {
        securityEvaluator.validateExportAccess(tenantId, principal, "GST");
        String shopName = getShopName(tenantId);
        String period = formatPeriod(start, end);

        GstAnalyticsDto gst = analyticsService.generateGstAnalytics(tenantId, start, end);
        List<HsnSummaryDto> hsnList = gstReportService.generateHsnSummary(tenantId, start, end);

        Document doc = new Document(PageSize.A4, 36f, 36f, 36f, 36f);
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            PdfWriter writer = PdfWriter.getInstance(doc, baos);
            writer.setPageEvent(new ReportPdfExporter.PdfHeaderFooter(shopName, "GST Statutory Compliance", pdfExporter));
            doc.open();

            String notice = gst.isGstRegistered()
                    ? "GSTIN: " + gst.getGstin() + " (" + gst.getRegistrationType() + ") | " + gst.getItcNotice()
                    : "Shop is not registered under GST. No statutory tax liability recorded.";
            pdfExporter.addReportTitle(doc, shopName, "GST Compliance & Tax Summary Report", period, notice);

            Map<String, String> summaryMap = new LinkedHashMap<>();
            summaryMap.put("Taxable Value", formatInr(gst.getTotalTaxableValue()));
            summaryMap.put("Total Output Tax", formatInr(gst.getTotalOutputTax()));
            summaryMap.put("Credit Notes Tax", formatInr(gst.getTotalCreditNoteTax()));
            summaryMap.put("Net Tax Liability", formatInr(gst.getNetOutputTaxLiability()));
            summaryMap.put("Eligible ITC", formatInr(gst.getEligibleItc()));
            pdfExporter.addSummaryMetrics(doc, summaryMap);

            Paragraph pHsn = new Paragraph("HSN / SAC Summary Breakdown",
                    pdfExporter.getFont(11, com.lowagie.text.Font.BOLD, new Color(30, 41, 59)));
            pHsn.setSpacingBefore(10f);
            pHsn.setSpacingAfter(6f);
            doc.add(pHsn);

            PdfPTable table = new PdfPTable(6);
            table.setWidthPercentage(100f);
            table.setHeaderRows(1);
            table.setWidths(new float[]{2.0f, 3.5f, 1.8f, 2.5f, 2.5f, 2.5f});

            table.addCell(pdfExporter.createHeaderCell("HSN Code"));
            table.addCell(pdfExporter.createHeaderCell("Description"));
            table.addCell(pdfExporter.createHeaderCell("Quantity"));
            table.addCell(pdfExporter.createHeaderCell("Total Value (₹)"));
            table.addCell(pdfExporter.createHeaderCell("Taxable (₹)"));
            table.addCell(pdfExporter.createHeaderCell("Total Tax (₹)"));

            boolean even = false;
            for (HsnSummaryDto h : hsnList) {
                table.addCell(pdfExporter.createDataCell(h.getHsnCode(), Element.ALIGN_CENTER, even));
                table.addCell(pdfExporter.createDataCell(h.getDescription(), Element.ALIGN_LEFT, even));
                table.addCell(pdfExporter.createDataCell(String.valueOf(h.getTotalQuantity()), Element.ALIGN_RIGHT, even));
                table.addCell(pdfExporter.createDataCell(formatInr(h.getTotalValue()), Element.ALIGN_RIGHT, even));
                table.addCell(pdfExporter.createDataCell(formatInr(h.getTaxableValue()), Element.ALIGN_RIGHT, even));
                table.addCell(pdfExporter.createDataCell(formatInr(h.getTotalTax()), Element.ALIGN_RIGHT, even));
                even = !even;
            }

            doc.add(table);
            doc.close();
            return baos.toByteArray();
        } catch (Exception e) {
            log.error("Failed to export GST PDF", e);
            throw new RuntimeException("Could not generate GST PDF export", e);
        }
    }

    // =========================================================================
    // 7. CATEGORY REPORT EXPORTS (Backward-Compatible 12 Categories)
    // =========================================================================

    public byte[] exportCategoryExcel(String tenantId, String category, UserPrincipal principal) {
        String cat = (category != null) ? category.toUpperCase().trim() : "SALES";
        securityEvaluator.validateExportAccess(tenantId, principal, cat);
        String shopName = getShopName(tenantId);

        CategoryReportDto report = analyticsService.generateCategoryReport(tenantId, cat, principal);
        validateRowLimit(report.getTableRows().size(), cat + " Category Report");

        try (Workbook workbook = new XSSFWorkbook()) {
            Styles styles = excelExporter.createStyles(workbook);

            Sheet sheet = workbook.createSheet("Report Data");
            int r = excelExporter.writeReportHeader(sheet, styles, shopName, cat + " Report", report.getPeriod(), null);

            // Table Headers
            Row hRow = sheet.createRow(r++);
            for (int i = 0; i < report.getTableHeaders().size(); i++) {
                Cell cell = hRow.createCell(i);
                cell.setCellValue(report.getTableHeaders().get(i));
                cell.setCellStyle(styles.headerStyle);
            }

            // Table Rows
            for (Map<String, Object> rowMap : report.getTableRows()) {
                Row row = sheet.createRow(r++);
                for (int cIdx = 0; cIdx < report.getTableHeaders().size(); cIdx++) {
                    String h = report.getTableHeaders().get(cIdx);
                    Object val = rowMap.get(h);
                    Cell cell = row.createCell(cIdx);
                    if (val instanceof Number num) {
                        cell.setCellValue(num.doubleValue());
                        String hLow = h.toLowerCase();
                        if (h.contains("₹") || hLow.contains("price") || hLow.contains("amount") || hLow.contains("valuation") || hLow.contains("balance")) {
                            cell.setCellStyle(styles.currencyStyle);
                        } else {
                            cell.setCellStyle(styles.integerStyle);
                        }
                    } else {
                        cell.setCellValue(ReportExcelExporter.sanitize(val != null ? val.toString() : "-"));
                        cell.setCellStyle(styles.stringStyle);
                    }
                }
            }

            sheet.createFreezePane(0, 4);
            excelExporter.autoSizeColumns(sheet, report.getTableHeaders().size());

            return excelExporter.toByteArray(workbook);
        } catch (Exception e) {
            log.error("Failed to export category Excel: {}", cat, e);
            throw new RuntimeException("Could not generate category Excel export: " + cat, e);
        }
    }

    public byte[] exportCategoryPdf(String tenantId, String category, UserPrincipal principal) {
        String cat = (category != null) ? category.toUpperCase().trim() : "SALES";
        securityEvaluator.validateExportAccess(tenantId, principal, cat);
        String shopName = getShopName(tenantId);

        CategoryReportDto report = analyticsService.generateCategoryReport(tenantId, cat, principal);
        validateRowLimit(report.getTableRows().size(), cat + " Category Report");

        boolean wide = report.getTableHeaders().size() > 5;
        Document doc = new Document(wide ? PageSize.A4.rotate() : PageSize.A4, 36f, 36f, 36f, 36f);
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            PdfWriter writer = PdfWriter.getInstance(doc, baos);
            writer.setPageEvent(new ReportPdfExporter.PdfHeaderFooter(shopName, cat + " Report", pdfExporter));
            doc.open();

            pdfExporter.addReportTitle(doc, shopName, cat + " Report", report.getPeriod(), null);

            if (report.getSummaryMetrics() != null && !report.getSummaryMetrics().isEmpty()) {
                Map<String, String> summaryMap = new LinkedHashMap<>();
                report.getSummaryMetrics().forEach((k, v) -> summaryMap.put(k, String.valueOf(v)));
                pdfExporter.addSummaryMetrics(doc, summaryMap);
            }

            if (!report.getTableHeaders().isEmpty()) {
                PdfPTable table = new PdfPTable(report.getTableHeaders().size());
                table.setWidthPercentage(100f);
                table.setHeaderRows(1);

                for (String header : report.getTableHeaders()) {
                    table.addCell(pdfExporter.createHeaderCell(header));
                }

                boolean even = false;
                for (Map<String, Object> rowMap : report.getTableRows()) {
                    for (String header : report.getTableHeaders()) {
                        Object val = rowMap.get(header);
                        table.addCell(pdfExporter.createDataCell(val != null ? val.toString() : "-", Element.ALIGN_LEFT, even));
                    }
                    even = !even;
                }
                doc.add(table);
            }

            doc.close();
            return baos.toByteArray();
        } catch (Exception e) {
            log.error("Failed to export category PDF: {}", cat, e);
            throw new RuntimeException("Could not generate category PDF export: " + cat, e);
        }
    }

    // =========================================================================
    // 14. CUSTOM REPORT EXPORTS (Excel & PDF)
    // =========================================================================

    public byte[] exportCustomReportPdf(String tenantId, CustomReportResultDto result, UserPrincipal principal) {
        securityEvaluator.validateExportAccess(tenantId, principal, "SALES");
        String shopName = getShopName(tenantId);
        validateRowLimit(result.getRows().size(), "Custom Report");

        String period = result.getStartDate() + " to " + result.getEndDate() + " (Asia/Kolkata)";
        String title = result.getName() != null && !result.getName().isBlank() ? result.getName() : "Custom Sales Report";

        boolean wide = result.getHeaders().size() > 5;
        Document doc = new Document(wide ? PageSize.A4.rotate() : PageSize.A4, 36f, 36f, 36f, 36f);
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            PdfWriter writer = PdfWriter.getInstance(doc, baos);
            writer.setPageEvent(new ReportPdfExporter.PdfHeaderFooter(shopName, title, pdfExporter));
            doc.open();

            pdfExporter.addReportTitle(doc, shopName, title, period, null);

            if (result.getSummaryTotals() != null && !result.getSummaryTotals().isEmpty()) {
                Map<String, String> summaryMap = new LinkedHashMap<>();
                result.getSummaryTotals().forEach((k, v) -> summaryMap.put(k, String.valueOf(v)));
                pdfExporter.addSummaryMetrics(doc, summaryMap);
            }

            if (!result.getHeaders().isEmpty()) {
                PdfPTable table = new PdfPTable(result.getHeaders().size());
                table.setWidthPercentage(100f);
                table.setHeaderRows(1);

                for (String header : result.getHeaders()) {
                    table.addCell(pdfExporter.createHeaderCell(header));
                }

                boolean even = false;
                for (Map<String, Object> rowMap : result.getRows()) {
                    for (String header : result.getHeaders()) {
                        Object val = rowMap.get(header);
                        table.addCell(pdfExporter.createDataCell(val != null ? val.toString() : "-", Element.ALIGN_LEFT, even));
                    }
                    even = !even;
                }
                doc.add(table);
            }

            doc.close();
            return baos.toByteArray();
        } catch (IllegalArgumentException | IllegalStateException | org.springframework.security.access.AccessDeniedException e) {
            throw e;
        } catch (Exception e) {
            log.error("Failed to export custom report PDF", e);
            throw new RuntimeException("Could not generate custom report PDF export", e);
        }
    }

    public byte[] exportCustomReportExcel(String tenantId, CustomReportResultDto result, UserPrincipal principal) {
        securityEvaluator.validateExportAccess(tenantId, principal, "SALES");
        String shopName = getShopName(tenantId);
        validateRowLimit(result.getRows().size(), "Custom Report");

        String period = result.getStartDate() + " to " + result.getEndDate() + " (Asia/Kolkata)";
        String title = result.getName() != null && !result.getName().isBlank() ? result.getName() : "Custom Sales Report";

        try (Workbook workbook = new XSSFWorkbook()) {
            Styles styles = excelExporter.createStyles(workbook);
            Sheet sheet = workbook.createSheet("Custom Report");

            int r = excelExporter.writeReportHeader(sheet, styles, shopName, title, period, null);

            if (result.getSummaryTotals() != null && !result.getSummaryTotals().isEmpty()) {
                Row sumLabelRow = sheet.createRow(r++);
                Cell lc = sumLabelRow.createCell(0);
                lc.setCellValue("Summary Totals:");
                lc.setCellStyle(styles.boldTotalStringStyle);

                for (Map.Entry<String, Object> entry : result.getSummaryTotals().entrySet()) {
                    Row sumRow = sheet.createRow(r++);
                    sumRow.createCell(0).setCellValue(ReportExcelExporter.sanitize(entry.getKey()));
                    sumRow.getCell(0).setCellStyle(styles.stringStyle);
                    sumRow.createCell(1).setCellValue(ReportExcelExporter.sanitize(String.valueOf(entry.getValue())));
                    sumRow.getCell(1).setCellStyle(styles.boldTotalStringStyle);
                }
                r++; // empty spacer
            }

            // Table headers
            Row hRow = sheet.createRow(r++);
            for (int i = 0; i < result.getHeaders().size(); i++) {
                Cell c = hRow.createCell(i);
                c.setCellValue(ReportExcelExporter.sanitize(result.getHeaders().get(i)));
                c.setCellStyle(styles.headerStyle);
            }

            // Table data
            for (Map<String, Object> rowMap : result.getRows()) {
                Row row = sheet.createRow(r++);
                for (int i = 0; i < result.getHeaders().size(); i++) {
                    String h = result.getHeaders().get(i);
                    Object val = rowMap.get(h);
                    Cell cell = row.createCell(i);
                    if (val instanceof Number num) {
                        cell.setCellValue(num.doubleValue());
                        cell.setCellStyle(styles.integerStyle);
                    } else {
                        cell.setCellValue(ReportExcelExporter.sanitize(val != null ? val.toString() : "-"));
                        cell.setCellStyle(styles.stringStyle);
                    }
                }
            }

            excelExporter.autoSizeColumns(sheet, result.getHeaders().size());

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            workbook.write(baos);
            return baos.toByteArray();
        } catch (IllegalArgumentException | IllegalStateException | org.springframework.security.access.AccessDeniedException e) {
            throw e;
        } catch (Exception e) {
            log.error("Failed to export custom report Excel", e);
            throw new RuntimeException("Could not generate custom report Excel export", e);
        }
    }

    // =========================================================================
    // 9. STAFF PERFORMANCE EXPORTS (Phase 5.2 / 5.8)
    // =========================================================================

    public byte[] exportStaffPerformanceExcel(String tenantId, Instant start, Instant end, UserPrincipal principal) {
        securityEvaluator.validateExportAccess(tenantId, principal, "SALESPERSON_PERFORMANCE");
        StaffPerformanceReportDto report = analyticsService.generateStaffPerformanceReport(tenantId, start, end, principal);
        List<SalespersonPerformanceDto> rows = report.getSalespersons() != null ? report.getSalespersons() : List.of();
        validateRowLimit(rows.size(), "Staff Performance");

        String shopName = getShopName(tenantId);
        String period = formatPeriod(report.getPeriodStart(), report.getPeriodEnd());

        try (Workbook workbook = new XSSFWorkbook()) {
            Styles styles = excelExporter.createStyles(workbook);
            Sheet sheet = workbook.createSheet("Staff Performance");
            int r = excelExporter.writeReportHeader(sheet, styles, shopName,
                    "Staff & Salesperson Performance (" + report.getScope() + ")", period,
                    "Return rate is attributed to original sale salesperson (SALES_COHORT_RETURN_RATE).");

            String[] headers = {
                    "Salesperson", "Attribution", "Invoices", "Gross Billing",
                    "Units Sold", "Avg Order Value", "Origin Returns", "Returned Units",
                    "Return Rate (%)", "Processed Returns", "Processed Refunds"
            };
            Row hRow = sheet.createRow(r++);
            for (int i = 0; i < headers.length; i++) {
                Cell c = hRow.createCell(i);
                c.setCellValue(headers[i]);
                c.setCellStyle(styles.headerStyle);
            }

            for (SalespersonPerformanceDto sp : rows) {
                Row row = sheet.createRow(r++);
                writeStringCell(row, 0, sp.getStaffName(), styles);
                writeStringCell(row, 1, sp.getAttributionType(), styles);
                writeLongCell(row, 2, sp.getCompletedInvoices(), styles);
                writeCurrencyCell(row, 3, sp.getGrossBilling(), styles);
                writeLongCell(row, 4, sp.getUnitsSold(), styles);
                writeCurrencyCell(row, 5, sp.getAverageOrderValue(), styles);
                writeLongCell(row, 6, sp.getOriginReturnCount(), styles);
                writeLongCell(row, 7, sp.getOriginReturnedUnits(), styles);
                writeStringCell(row, 8, sp.getReturnRateUnits() != null ? sp.getReturnRateUnits() + "%" : "N/A", styles);
                writeLongCell(row, 9, sp.getProcessedReturnCount(), styles);
                writeCurrencyCell(row, 10, sp.getProcessedRefundAmount(), styles);
            }

            excelExporter.autoSizeColumns(sheet, headers.length);
            return excelExporter.toByteArray(workbook);
        } catch (IllegalArgumentException | IllegalStateException | AccessDeniedException e) {
            throw e;
        } catch (Exception e) {
            log.error("Failed to export staff performance Excel", e);
            throw new RuntimeException("Could not generate staff performance Excel export", e);
        }
    }

    public byte[] exportStaffPerformancePdf(String tenantId, Instant start, Instant end, UserPrincipal principal) {
        securityEvaluator.validateExportAccess(tenantId, principal, "SALESPERSON_PERFORMANCE");
        StaffPerformanceReportDto report = analyticsService.generateStaffPerformanceReport(tenantId, start, end, principal);
        List<SalespersonPerformanceDto> rows = report.getSalespersons() != null ? report.getSalespersons() : List.of();
        validateRowLimit(rows.size(), "Staff Performance");

        String shopName = getShopName(tenantId);
        String period = formatPeriod(report.getPeriodStart(), report.getPeriodEnd());

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4.rotate(), 30, 30, 40, 40);
            PdfWriter writer = PdfWriter.getInstance(doc, baos);
            writer.setPageEvent(new ReportPdfExporter.PdfHeaderFooter(shopName, "Staff Performance Report", pdfExporter));
            doc.open();

            pdfExporter.addReportTitle(doc, shopName, "Staff & Salesperson Performance (" + report.getScope() + ")", period,
                    "Return rate is attributed to original sale salesperson (SALES_COHORT_RETURN_RATE).");

            Map<String, String> summary = new LinkedHashMap<>();
            summary.put("Total Attributed Sales", formatInr(report.getTotalAttributedSales()));
            summary.put("Completed Invoices", String.valueOf(report.getTotalCompletedInvoices() != null ? report.getTotalCompletedInvoices() : 0));
            summary.put("Total Units Sold", String.valueOf(report.getTotalUnitsSold() != null ? report.getTotalUnitsSold() : 0));
            summary.put("Top Performer", report.getTopPerformerName() != null ? report.getTopPerformerName() : "-");
            pdfExporter.addSummaryMetrics(doc, summary);

            PdfPTable table = new PdfPTable(8);
            table.setWidthPercentage(100);
            for (String h : List.of("Salesperson", "Invoices", "Gross Billing", "Units", "AOV", "Origin Returns", "Return Rate", "Processed Refunds")) {
                table.addCell(pdfExporter.createHeaderCell(h));
            }
            boolean even = false;
            for (SalespersonPerformanceDto sp : rows) {
                table.addCell(pdfExporter.createDataCell(sp.getStaffName(), Element.ALIGN_LEFT, even));
                table.addCell(pdfExporter.createDataCell(String.valueOf(sp.getCompletedInvoices() != null ? sp.getCompletedInvoices() : 0), Element.ALIGN_RIGHT, even));
                table.addCell(pdfExporter.createDataCell(formatInr(sp.getGrossBilling()), Element.ALIGN_RIGHT, even));
                table.addCell(pdfExporter.createDataCell(String.valueOf(sp.getUnitsSold() != null ? sp.getUnitsSold() : 0), Element.ALIGN_RIGHT, even));
                table.addCell(pdfExporter.createDataCell(formatInr(sp.getAverageOrderValue()), Element.ALIGN_RIGHT, even));
                table.addCell(pdfExporter.createDataCell(String.valueOf(sp.getOriginReturnCount() != null ? sp.getOriginReturnCount() : 0), Element.ALIGN_RIGHT, even));
                table.addCell(pdfExporter.createDataCell(sp.getReturnRateUnits() != null ? sp.getReturnRateUnits() + "%" : "N/A", Element.ALIGN_RIGHT, even));
                table.addCell(pdfExporter.createDataCell(formatInr(sp.getProcessedRefundAmount()), Element.ALIGN_RIGHT, even));
                even = !even;
            }
            doc.add(table);
            doc.close();
            return baos.toByteArray();
        } catch (IllegalArgumentException | IllegalStateException | AccessDeniedException e) {
            throw e;
        } catch (Exception e) {
            log.error("Failed to export staff performance PDF", e);
            throw new RuntimeException("Could not generate staff performance PDF export", e);
        }
    }

    // =========================================================================
    // 10. BRAND & CATEGORY CONTRIBUTION EXPORTS (Phase 5.3 / 5.8)
    // =========================================================================

    public byte[] exportContributionExcel(String tenantId, Instant start, Instant end, UserPrincipal principal) {
        securityEvaluator.validateExportAccess(tenantId, principal, "BRANDS_CATEGORIES");
        BrandCategoryContributionDto dto = analyticsService.generateBrandCategoryContribution(tenantId, start, end);
        List<BrandContributionDto> brands = dto.getBrands() != null ? dto.getBrands() : List.of();
        List<CategoryContributionDto> categories = dto.getCategories() != null ? dto.getCategories() : List.of();
        validateRowLimit(brands.size() + categories.size(), "Brand & Category Contribution");

        String shopName = getShopName(tenantId);
        String period = formatPeriod(dto.getStartDate(), dto.getEndDate());

        try (Workbook workbook = new XSSFWorkbook()) {
            Styles styles = excelExporter.createStyles(workbook);
            writeContributionSheet(workbook.createSheet("Brand Contribution"), styles, shopName,
                    "Brand Contribution Analytics", period, "Brand",
                    brands.stream().map(b -> new Object[]{
                            b.getBrandName(), b.getGrossSalesAmount(), b.getDiscountAmount(),
                            b.getNetItemSalesAmount(), b.getUnitsSold(), b.getInvoiceCount(),
                            b.getRevenueSharePercentage(), b.getUnitSharePercentage(),
                            b.getReturnedUnits(), b.getReturnedRefundAmount()
                    }).toList());

            writeContributionSheet(workbook.createSheet("Category Contribution"), styles, shopName,
                    "Category Contribution Analytics", period, "Category",
                    categories.stream().map(c -> new Object[]{
                            c.getCategoryName(), c.getGrossSalesAmount(), c.getDiscountAmount(),
                            c.getNetItemSalesAmount(), c.getUnitsSold(), c.getInvoiceCount(),
                            c.getRevenueSharePercentage(), c.getUnitSharePercentage(),
                            c.getReturnedUnits(), c.getReturnedRefundAmount()
                    }).toList());

            return excelExporter.toByteArray(workbook);
        } catch (IllegalArgumentException | IllegalStateException | AccessDeniedException e) {
            throw e;
        } catch (Exception e) {
            log.error("Failed to export contribution Excel", e);
            throw new RuntimeException("Could not generate contribution Excel export", e);
        }
    }

    private void writeContributionSheet(Sheet sheet, Styles styles, String shopName, String title,
                                        String period, String entityCol, List<Object[]> rows) {
        int r = excelExporter.writeReportHeader(sheet, styles, shopName, title, period,
                "Item-level net sales & period counter returns (ITEM_LEVEL_NET_SALES_AND_PERIOD_COUNTER_RETURNS).");
        String[] headers = {
                entityCol, "Gross Sales", "Discounts", "Net Item Sales", "Units Sold",
                "Invoices", "Revenue Share (%)", "Unit Share (%)", "Returned Units", "Refund Amount"
        };
        Row hRow = sheet.createRow(r++);
        for (int i = 0; i < headers.length; i++) {
            Cell c = hRow.createCell(i);
            c.setCellValue(headers[i]);
            c.setCellStyle(styles.headerStyle);
        }
        for (Object[] vals : rows) {
            Row row = sheet.createRow(r++);
            writeStringCell(row, 0, String.valueOf(vals[0]), styles);
            writeCurrencyCell(row, 1, (BigDecimal) vals[1], styles);
            writeCurrencyCell(row, 2, (BigDecimal) vals[2], styles);
            writeCurrencyCell(row, 3, (BigDecimal) vals[3], styles);
            writeLongCell(row, 4, (Long) vals[4], styles);
            writeLongCell(row, 5, (Long) vals[5], styles);
            writeStringCell(row, 6, vals[6] != null ? vals[6] + "%" : "0%", styles);
            writeStringCell(row, 7, vals[7] != null ? vals[7] + "%" : "0%", styles);
            writeLongCell(row, 8, (Long) vals[8], styles);
            writeCurrencyCell(row, 9, (BigDecimal) vals[9], styles);
        }
        excelExporter.autoSizeColumns(sheet, headers.length);
    }

    public byte[] exportContributionPdf(String tenantId, Instant start, Instant end, UserPrincipal principal) {
        securityEvaluator.validateExportAccess(tenantId, principal, "BRANDS_CATEGORIES");
        BrandCategoryContributionDto dto = analyticsService.generateBrandCategoryContribution(tenantId, start, end);
        List<BrandContributionDto> brands = dto.getBrands() != null ? dto.getBrands() : List.of();
        List<CategoryContributionDto> categories = dto.getCategories() != null ? dto.getCategories() : List.of();
        validateRowLimit(brands.size() + categories.size(), "Brand & Category Contribution");

        String shopName = getShopName(tenantId);
        String period = formatPeriod(dto.getStartDate(), dto.getEndDate());

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4.rotate(), 30, 30, 40, 40);
            PdfWriter writer = PdfWriter.getInstance(doc, baos);
            writer.setPageEvent(new ReportPdfExporter.PdfHeaderFooter(shopName, "Brand & Category Contribution", pdfExporter));
            doc.open();

            pdfExporter.addReportTitle(doc, shopName, "Brand & Category Contribution Analytics", period,
                    "Item-level net sales & period counter returns.");
            Map<String, String> summary = new LinkedHashMap<>();
            summary.put("Total Gross Sales", formatInr(dto.getTotalGrossSales()));
            summary.put("Total Net Item Sales", formatInr(dto.getTotalNetSales()));
            summary.put("Total Units Sold", String.valueOf(dto.getTotalUnitsSold() != null ? dto.getTotalUnitsSold() : 0));
            summary.put("Total Invoices", String.valueOf(dto.getTotalInvoices() != null ? dto.getTotalInvoices() : 0));
            pdfExporter.addSummaryMetrics(doc, summary);

            addContributionPdfTable(doc, "Brand Breakdown", "Brand",
                    brands.stream().map(b -> new String[]{
                            b.getBrandName(), formatInr(b.getNetItemSalesAmount()),
                            String.valueOf(b.getUnitsSold() != null ? b.getUnitsSold() : 0),
                            (b.getRevenueSharePercentage() != null ? b.getRevenueSharePercentage() : BigDecimal.ZERO) + "%",
                            (b.getUnitSharePercentage() != null ? b.getUnitSharePercentage() : BigDecimal.ZERO) + "%",
                            formatInr(b.getReturnedRefundAmount())
                    }).toList());

            doc.add(new Paragraph(" "));
            addContributionPdfTable(doc, "Category Breakdown", "Category",
                    categories.stream().map(c -> new String[]{
                            c.getCategoryName(), formatInr(c.getNetItemSalesAmount()),
                            String.valueOf(c.getUnitsSold() != null ? c.getUnitsSold() : 0),
                            (c.getRevenueSharePercentage() != null ? c.getRevenueSharePercentage() : BigDecimal.ZERO) + "%",
                            (c.getUnitSharePercentage() != null ? c.getUnitSharePercentage() : BigDecimal.ZERO) + "%",
                            formatInr(c.getReturnedRefundAmount())
                    }).toList());

            doc.close();
            return baos.toByteArray();
        } catch (IllegalArgumentException | IllegalStateException | AccessDeniedException e) {
            throw e;
        } catch (Exception e) {
            log.error("Failed to export contribution PDF", e);
            throw new RuntimeException("Could not generate contribution PDF export", e);
        }
    }

    private void addContributionPdfTable(Document doc, String heading, String entityCol, List<String[]> rows) throws Exception {
        Paragraph p = new Paragraph(pdfExporter.createPhrase(heading, 11, com.lowagie.text.Font.BOLD, new Color(30, 41, 59)));
        p.setSpacingAfter(6);
        doc.add(p);

        PdfPTable table = new PdfPTable(6);
        table.setWidthPercentage(100);
        for (String h : List.of(entityCol, "Net Item Sales", "Units Sold", "Rev Share", "Unit Share", "Return Refunds")) {
            table.addCell(pdfExporter.createHeaderCell(h));
        }
        boolean even = false;
        for (String[] r : rows) {
            table.addCell(pdfExporter.createDataCell(r[0], Element.ALIGN_LEFT, even));
            for (int i = 1; i < r.length; i++) {
                table.addCell(pdfExporter.createDataCell(r[i], Element.ALIGN_RIGHT, even));
            }
            even = !even;
        }
        doc.add(table);
    }

    // =========================================================================
    // 11. PLATFORM CONSOLIDATION EXPORTS (SUPER_ADMIN ONLY, Phase 5.7A / 5.8)
    // =========================================================================

    public byte[] exportPlatformConsolidationExcel(
            Instant start, Instant end, List<String> tenantIds, String sortBy, String sortDirection, UserPrincipal principal
    ) {
        requireSuperAdmin(principal);
        PlatformConsolidationDto dto = platformConsolidationService.generatePlatformConsolidation(
                start, end, tenantIds, sortBy, sortDirection, 0, PlatformConsolidationService.MAX_PAGE_SIZE);
        List<TenantConsolidationRowDto> rows = dto.getTenants() != null ? dto.getTenants() : List.of();
        validateRowLimit(rows.size(), "Platform Consolidation");

        String period = formatPeriod(dto.getStartDate(), dto.getEndDate());
        String gapNotice = "V28 UNSUPPORTED_DATA_GAP: Intra-tenant branches, godowns/warehouses, and inter-store stock transfers are not modeled in V28 ("
                + String.join(", ", dto.getUnsupportedDataGaps() != null ? dto.getUnsupportedDataGaps() : List.of()) + ").";

        try (Workbook workbook = new XSSFWorkbook()) {
            Styles styles = excelExporter.createStyles(workbook);
            Sheet sheet = workbook.createSheet("Platform Consolidation");
            int r = excelExporter.writeReportHeader(sheet, styles, "Footwear SaaS Platform",
                    "Multi-Tenant Platform Consolidation (SUPER_ADMIN)", period, gapNotice);

            String[] headers = {
                    "Tenant ID", "Shop Name", "City", "Invoices", "Units Sold",
                    "Gross Billing", "Net Billing", "Collections", "Returns Refund",
                    "Outstanding Udhari", "Stock Units", "Stock Valuation"
            };
            Row hRow = sheet.createRow(r++);
            for (int i = 0; i < headers.length; i++) {
                Cell c = hRow.createCell(i);
                c.setCellValue(headers[i]);
                c.setCellStyle(styles.headerStyle);
            }

            for (TenantConsolidationRowDto t : rows) {
                Row row = sheet.createRow(r++);
                writeStringCell(row, 0, t.getTenantId(), styles);
                writeStringCell(row, 1, t.getTenantName(), styles);
                writeStringCell(row, 2, t.getCity() != null ? t.getCity() : "-", styles);
                writeLongCell(row, 3, t.getInvoiceCount(), styles);
                writeLongCell(row, 4, t.getUnitsSold(), styles);
                writeCurrencyCell(row, 5, t.getGrossBilling(), styles);
                writeCurrencyCell(row, 6, t.getNetBilling(), styles);
                writeCurrencyCell(row, 7, t.getCollections(), styles);
                writeCurrencyCell(row, 8, t.getReturnsRefund(), styles);
                writeCurrencyCell(row, 9, t.getOutstandingUdhari(), styles);
                writeLongCell(row, 10, t.getStockUnits(), styles);
                writeCurrencyCell(row, 11, t.getStockRetailValuation(), styles);
            }

            excelExporter.autoSizeColumns(sheet, headers.length);
            return excelExporter.toByteArray(workbook);
        } catch (IllegalArgumentException | IllegalStateException | AccessDeniedException e) {
            throw e;
        } catch (Exception e) {
            log.error("Failed to export platform consolidation Excel", e);
            throw new RuntimeException("Could not generate platform consolidation Excel export", e);
        }
    }

    public byte[] exportPlatformConsolidationPdf(
            Instant start, Instant end, List<String> tenantIds, String sortBy, String sortDirection, UserPrincipal principal
    ) {
        requireSuperAdmin(principal);
        PlatformConsolidationDto dto = platformConsolidationService.generatePlatformConsolidation(
                start, end, tenantIds, sortBy, sortDirection, 0, PlatformConsolidationService.MAX_PAGE_SIZE);
        List<TenantConsolidationRowDto> rows = dto.getTenants() != null ? dto.getTenants() : List.of();
        validateRowLimit(rows.size(), "Platform Consolidation");

        String period = formatPeriod(dto.getStartDate(), dto.getEndDate());
        String gapNotice = "V28 UNSUPPORTED_DATA_GAP: Intra-tenant branches, godowns/warehouses, and inter-store stock transfers are not modeled in V28 ("
                + String.join(", ", dto.getUnsupportedDataGaps() != null ? dto.getUnsupportedDataGaps() : List.of()) + ").";

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4.rotate(), 30, 30, 40, 40);
            PdfWriter writer = PdfWriter.getInstance(doc, baos);
            writer.setPageEvent(new ReportPdfExporter.PdfHeaderFooter("Footwear SaaS Platform", "Platform Consolidation", pdfExporter));
            doc.open();

            pdfExporter.addReportTitle(doc, "Footwear SaaS Platform", "Multi-Tenant Platform Consolidation", period, gapNotice);

            Map<String, String> summary = new LinkedHashMap<>();
            summary.put("Active / Matched Tenants", dto.getTotalActiveTenants() + " / " + dto.getMatchedTenants());
            summary.put("Total Net Billing", formatInr(dto.getTotalNetBilling()));
            summary.put("Total Collections", formatInr(dto.getTotalCollections()));
            summary.put("Total Stock Units", String.valueOf(dto.getTotalStockUnits()));
            pdfExporter.addSummaryMetrics(doc, summary);

            PdfPTable table = new PdfPTable(8);
            table.setWidthPercentage(100);
            for (String h : List.of("Tenant", "Invoices", "Units", "Net Billing", "Collections", "Udhari", "Stock Units", "Stock Value")) {
                table.addCell(pdfExporter.createHeaderCell(h));
            }
            boolean even = false;
            for (TenantConsolidationRowDto t : rows) {
                table.addCell(pdfExporter.createDataCell(t.getTenantName(), Element.ALIGN_LEFT, even));
                table.addCell(pdfExporter.createDataCell(String.valueOf(t.getInvoiceCount()), Element.ALIGN_RIGHT, even));
                table.addCell(pdfExporter.createDataCell(String.valueOf(t.getUnitsSold()), Element.ALIGN_RIGHT, even));
                table.addCell(pdfExporter.createDataCell(formatInr(t.getNetBilling()), Element.ALIGN_RIGHT, even));
                table.addCell(pdfExporter.createDataCell(formatInr(t.getCollections()), Element.ALIGN_RIGHT, even));
                table.addCell(pdfExporter.createDataCell(formatInr(t.getOutstandingUdhari()), Element.ALIGN_RIGHT, even));
                table.addCell(pdfExporter.createDataCell(String.valueOf(t.getStockUnits()), Element.ALIGN_RIGHT, even));
                table.addCell(pdfExporter.createDataCell(formatInr(t.getStockRetailValuation()), Element.ALIGN_RIGHT, even));
                even = !even;
            }
            doc.add(table);
            doc.close();
            return baos.toByteArray();
        } catch (IllegalArgumentException | IllegalStateException | AccessDeniedException e) {
            throw e;
        } catch (Exception e) {
            log.error("Failed to export platform consolidation PDF", e);
            throw new RuntimeException("Could not generate platform consolidation PDF export", e);
        }
    }

    private void requireSuperAdmin(UserPrincipal principal) {
        if (principal == null || principal.getAuthorities().stream()
                .noneMatch(a -> "ROLE_SUPER_ADMIN".equals(a.getAuthority()))) {
            throw new AccessDeniedException("Platform consolidation export requires SUPER_ADMIN role");
        }
        if (platformConsolidationService == null) {
            throw new IllegalStateException("PlatformConsolidationService is not configured");
        }
    }

    private void writeStringCell(Row row, int col, String value, Styles styles) {
        Cell cell = row.createCell(col);
        cell.setCellValue(ReportExcelExporter.sanitize(value != null ? value : "-"));
        cell.setCellStyle(styles.stringStyle);
    }

    private void writeLongCell(Row row, int col, Long value, Styles styles) {
        Cell cell = row.createCell(col);
        cell.setCellValue(value != null ? value : 0L);
        cell.setCellStyle(styles.integerStyle);
    }

    private void writeCurrencyCell(Row row, int col, BigDecimal value, Styles styles) {
        Cell cell = row.createCell(col);
        cell.setCellValue(value != null ? value.doubleValue() : 0.0);
        cell.setCellStyle(styles.currencyStyle);
    }

    // =========================================================================
    // 12. LOCATION CONSOLIDATION & SALES COMPARISON EXPORTS (Phase 5.9)
    // =========================================================================

    public byte[] exportLocationConsolidationExcel(
            String tenantId, Instant start, Instant end, Long locationId, UserPrincipal principal
    ) {
        securityEvaluator.validateExportAccess(tenantId, principal, "LOCATION_CONSOLIDATION");
        if (locationConsolidationService == null) {
            throw new IllegalStateException("LocationConsolidationService is not configured");
        }
        Long effectiveLocId = resolveStaffExportLocation(tenantId, locationId, principal);
        LocationConsolidationDto dto = locationConsolidationService.generateConsolidation(tenantId, start, end, effectiveLocId);
        List<LocationConsolidationDto.LocationConsolidationRowDto> rows = dto.getLocations() != null ? dto.getLocations() : List.of();
        validateRowLimit(rows.size(), "Location Consolidation");

        String shopName = getShopName(tenantId);
        String period = formatPeriod(dto.getStartDate(), dto.getEndDate());
        String notice = "Physical Stock Conservation: " + dto.getTotalLocationStockUnits() + " on-hand + "
                + dto.getTotalInTransitUnits() + " in-transit = " + dto.getTotalConservedTenantStockUnits() + " units.";

        try (Workbook workbook = new XSSFWorkbook()) {
            Styles styles = excelExporter.createStyles(workbook);
            Sheet sheet = workbook.createSheet("Location Consolidation");
            int r = excelExporter.writeReportHeader(sheet, styles, shopName,
                    "Multi-Store & Warehouse Consolidation", period, notice);

            String[] headers = {
                    "Code", "Location Name", "Type", "Invoices", "Units Sold",
                    "Net Billing", "Returns Refund", "On-Hand Stock", "In-Transit Out", "In-Transit In", "Stock Valuation"
            };
            Row hRow = sheet.createRow(r++);
            for (int i = 0; i < headers.length; i++) {
                Cell c = hRow.createCell(i);
                c.setCellValue(headers[i]);
                c.setCellStyle(styles.headerStyle);
            }
            for (LocationConsolidationDto.LocationConsolidationRowDto loc : rows) {
                Row row = sheet.createRow(r++);
                writeStringCell(row, 0, loc.getCode(), styles);
                writeStringCell(row, 1, loc.getName(), styles);
                writeStringCell(row, 2, loc.getLocationType(), styles);
                writeLongCell(row, 3, loc.getInvoiceCount(), styles);
                writeLongCell(row, 4, loc.getUnitsSold(), styles);
                writeCurrencyCell(row, 5, loc.getNetBilling(), styles);
                writeCurrencyCell(row, 6, loc.getReturnsRefund(), styles);
                writeLongCell(row, 7, loc.getStockUnits(), styles);
                writeLongCell(row, 8, loc.getInTransitOutUnits(), styles);
                writeLongCell(row, 9, loc.getInTransitInUnits(), styles);
                writeCurrencyCell(row, 10, loc.getStockRetailValuation(), styles);
            }
            excelExporter.autoSizeColumns(sheet, headers.length);
            return excelExporter.toByteArray(workbook);
        } catch (IllegalArgumentException | IllegalStateException | AccessDeniedException e) {
            throw e;
        } catch (Exception e) {
            log.error("Failed to export location consolidation Excel", e);
            throw new RuntimeException("Could not generate location consolidation Excel export", e);
        }
    }

    public byte[] exportLocationConsolidationPdf(
            String tenantId, Instant start, Instant end, Long locationId, UserPrincipal principal
    ) {
        securityEvaluator.validateExportAccess(tenantId, principal, "LOCATION_CONSOLIDATION");
        if (locationConsolidationService == null) {
            throw new IllegalStateException("LocationConsolidationService is not configured");
        }
        Long effectiveLocId = resolveStaffExportLocation(tenantId, locationId, principal);
        LocationConsolidationDto dto = locationConsolidationService.generateConsolidation(tenantId, start, end, effectiveLocId);
        List<LocationConsolidationDto.LocationConsolidationRowDto> rows = dto.getLocations() != null ? dto.getLocations() : List.of();
        validateRowLimit(rows.size(), "Location Consolidation");

        String shopName = getShopName(tenantId);
        String period = formatPeriod(dto.getStartDate(), dto.getEndDate());
        String notice = "Physical Stock Conservation: " + dto.getTotalLocationStockUnits() + " on-hand + "
                + dto.getTotalInTransitUnits() + " in-transit = " + dto.getTotalConservedTenantStockUnits() + " units.";

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4.rotate(), 30, 30, 40, 40);
            PdfWriter writer = PdfWriter.getInstance(doc, baos);
            writer.setPageEvent(new ReportPdfExporter.PdfHeaderFooter(shopName, "Location Consolidation", pdfExporter));
            doc.open();
            pdfExporter.addReportTitle(doc, shopName, "Multi-Store & Warehouse Consolidation", period, notice);

            Map<String, String> summary = new LinkedHashMap<>();
            summary.put("Conserved Tenant Stock", dto.getTotalConservedTenantStockUnits() + " units");
            summary.put("On-Hand / In-Transit", dto.getTotalLocationStockUnits() + " / " + dto.getTotalInTransitUnits());
            summary.put("Total Net Billing", formatInr(dto.getTotalNetBilling()));
            summary.put("Stock Valuation", formatInr(dto.getTotalStockRetailValuation()));
            pdfExporter.addSummaryMetrics(doc, summary);

            PdfPTable table = new PdfPTable(8);
            table.setWidthPercentage(100);
            for (String h : List.of("Location", "Type", "Invoices", "Net Billing", "Returns", "On-Hand", "In-Transit Out/In", "Valuation")) {
                table.addCell(pdfExporter.createHeaderCell(h));
            }
            boolean even = false;
            for (LocationConsolidationDto.LocationConsolidationRowDto loc : rows) {
                table.addCell(pdfExporter.createDataCell(loc.getName() + " (" + loc.getCode() + ")", Element.ALIGN_LEFT, even));
                table.addCell(pdfExporter.createDataCell(loc.getLocationType(), Element.ALIGN_LEFT, even));
                table.addCell(pdfExporter.createDataCell(String.valueOf(loc.getInvoiceCount()), Element.ALIGN_RIGHT, even));
                table.addCell(pdfExporter.createDataCell(formatInr(loc.getNetBilling()), Element.ALIGN_RIGHT, even));
                table.addCell(pdfExporter.createDataCell(formatInr(loc.getReturnsRefund()), Element.ALIGN_RIGHT, even));
                table.addCell(pdfExporter.createDataCell(String.valueOf(loc.getStockUnits()), Element.ALIGN_RIGHT, even));
                table.addCell(pdfExporter.createDataCell(loc.getInTransitOutUnits() + " / " + loc.getInTransitInUnits(), Element.ALIGN_RIGHT, even));
                table.addCell(pdfExporter.createDataCell(formatInr(loc.getStockRetailValuation()), Element.ALIGN_RIGHT, even));
                even = !even;
            }
            doc.add(table);
            doc.close();
            return baos.toByteArray();
        } catch (IllegalArgumentException | IllegalStateException | AccessDeniedException e) {
            throw e;
        } catch (Exception e) {
            log.error("Failed to export location consolidation PDF", e);
            throw new RuntimeException("Could not generate location consolidation PDF export", e);
        }
    }

    public byte[] exportSalesComparisonExcel(
            String tenantId, Instant start, Instant end, String comparisonMode, UserPrincipal principal
    ) {
        securityEvaluator.validateExportAccess(tenantId, principal, "SALES");
        ComparativeSalesOverviewDto dto = analyticsService.generateComparativeSalesOverview(tenantId, start, end, comparisonMode);
        String shopName = getShopName(tenantId);
        String period = formatPeriod(dto.getCurrentPeriodStart(), dto.getCurrentPeriodEnd())
                + " vs " + formatPeriod(dto.getComparisonPeriodStart(), dto.getComparisonPeriodEnd());

        try (Workbook workbook = new XSSFWorkbook()) {
            Styles styles = excelExporter.createStyles(workbook);
            Sheet sheet = workbook.createSheet("Sales Comparison");
            int r = excelExporter.writeReportHeader(sheet, styles, shopName,
                    "Comparative Sales Overview (" + dto.getComparisonMode() + ")", period, null);

            String[] headers = {"Metric", "Current Period", "Comparison Period", "Absolute Delta", "% Change", "Status"};
            Row hRow = sheet.createRow(r++);
            for (int i = 0; i < headers.length; i++) {
                Cell c = hRow.createCell(i);
                c.setCellValue(headers[i]);
                c.setCellStyle(styles.headerStyle);
            }

            List<Map.Entry<String, ComparativeMetricDto>> metrics = List.of(
                    Map.entry("Gross Billing", dto.getGrossBilling()),
                    Map.entry("Invoice Count", dto.getInvoiceCount()),
                    Map.entry("Average Order Value", dto.getAverageOrderValue()),
                    Map.entry("Actual Collections", dto.getActualCollections()),
                    Map.entry("Net Billing Value", dto.getNetBillingValue())
            );
            for (Map.Entry<String, ComparativeMetricDto> entry : metrics) {
                ComparativeMetricDto m = entry.getValue();
                if (m == null) continue;
                Row row = sheet.createRow(r++);
                writeStringCell(row, 0, entry.getKey(), styles);
                writeCurrencyCell(row, 1, m.getCurrentValue(), styles);
                writeCurrencyCell(row, 2, m.getComparisonValue(), styles);
                writeCurrencyCell(row, 3, m.getAbsoluteDelta(), styles);
                writeStringCell(row, 4, m.getPercentageChange() != null ? m.getPercentageChange() + "%" : "N/A", styles);
                writeStringCell(row, 5, m.getStatus(), styles);
            }
            excelExporter.autoSizeColumns(sheet, headers.length);
            return excelExporter.toByteArray(workbook);
        } catch (IllegalArgumentException | IllegalStateException | AccessDeniedException e) {
            throw e;
        } catch (Exception e) {
            log.error("Failed to export sales comparison Excel", e);
            throw new RuntimeException("Could not generate sales comparison Excel export", e);
        }
    }

    public byte[] exportSalesComparisonPdf(
            String tenantId, Instant start, Instant end, String comparisonMode, UserPrincipal principal
    ) {
        securityEvaluator.validateExportAccess(tenantId, principal, "SALES");
        ComparativeSalesOverviewDto dto = analyticsService.generateComparativeSalesOverview(tenantId, start, end, comparisonMode);
        String shopName = getShopName(tenantId);
        String period = formatPeriod(dto.getCurrentPeriodStart(), dto.getCurrentPeriodEnd())
                + " vs " + formatPeriod(dto.getComparisonPeriodStart(), dto.getComparisonPeriodEnd());

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4.rotate(), 30, 30, 40, 40);
            PdfWriter writer = PdfWriter.getInstance(doc, baos);
            writer.setPageEvent(new ReportPdfExporter.PdfHeaderFooter(shopName, "Sales Comparison", pdfExporter));
            doc.open();
            pdfExporter.addReportTitle(doc, shopName, "Comparative Sales Overview (" + dto.getComparisonMode() + ")", period, null);

            PdfPTable table = new PdfPTable(6);
            table.setWidthPercentage(100);
            for (String h : List.of("Metric", "Current", "Comparison", "Delta", "% Change", "Status")) {
                table.addCell(pdfExporter.createHeaderCell(h));
            }
            List<Map.Entry<String, ComparativeMetricDto>> metrics = List.of(
                    Map.entry("Gross Billing", dto.getGrossBilling()),
                    Map.entry("Invoice Count", dto.getInvoiceCount()),
                    Map.entry("Average Order Value", dto.getAverageOrderValue()),
                    Map.entry("Actual Collections", dto.getActualCollections()),
                    Map.entry("Net Billing Value", dto.getNetBillingValue())
            );
            boolean even = false;
            for (Map.Entry<String, ComparativeMetricDto> entry : metrics) {
                ComparativeMetricDto m = entry.getValue();
                if (m == null) continue;
                table.addCell(pdfExporter.createDataCell(entry.getKey(), Element.ALIGN_LEFT, even));
                table.addCell(pdfExporter.createDataCell(String.valueOf(m.getCurrentValue()), Element.ALIGN_RIGHT, even));
                table.addCell(pdfExporter.createDataCell(String.valueOf(m.getComparisonValue()), Element.ALIGN_RIGHT, even));
                table.addCell(pdfExporter.createDataCell(String.valueOf(m.getAbsoluteDelta()), Element.ALIGN_RIGHT, even));
                table.addCell(pdfExporter.createDataCell(m.getPercentageChange() != null ? m.getPercentageChange() + "%" : "N/A", Element.ALIGN_RIGHT, even));
                table.addCell(pdfExporter.createDataCell(m.getStatus(), Element.ALIGN_LEFT, even));
                even = !even;
            }
            doc.add(table);
            doc.close();
            return baos.toByteArray();
        } catch (IllegalArgumentException | IllegalStateException | AccessDeniedException e) {
            throw e;
        } catch (Exception e) {
            log.error("Failed to export sales comparison PDF", e);
            throw new RuntimeException("Could not generate sales comparison PDF export", e);
        }
    }

    private Long resolveStaffExportLocation(String tenantId, Long requestedLocationId, UserPrincipal principal) {
        if (locationService == null || securityEvaluator.isShopOwnerOrSuperAdmin(principal) || principal == null) {
            return requestedLocationId;
        }
        Long assignedLocationId = locationService.resolveAssignedLocationId(tenantId, principal.getId());
        if (assignedLocationId != null) {
            if (requestedLocationId != null && !requestedLocationId.equals(assignedLocationId)) {
                throw new AccessDeniedException("Staff is restricted to assigned location ID: " + assignedLocationId);
            }
            return assignedLocationId;
        }
        return requestedLocationId;
    }

    // =========================================================================
    // 13. STOCK TRANSFERS EXPORTS (Phase 5.10)
    // =========================================================================

    public byte[] exportStockTransfersExcel(String tenantId, Long locationId, UserPrincipal principal) {
        securityEvaluator.validateExportAccess(tenantId, principal, "LOCATION_CONSOLIDATION");
        if (stockTransferService == null) {
            throw new IllegalStateException("StockTransferService is not configured");
        }
        Long effectiveLocId = resolveStaffExportLocation(tenantId, locationId, principal);
        List<com.footwear.saas.modules.locations.dto.LocationDtos.StockTransferDto> rows =
                stockTransferService.listTransfers(tenantId, effectiveLocId);
        validateRowLimit(rows.size(), "Stock Transfers");

        String shopName = getShopName(tenantId);
        try (Workbook workbook = new XSSFWorkbook()) {
            Styles styles = excelExporter.createStyles(workbook);
            Sheet sheet = workbook.createSheet("Stock Transfers");
            int r = excelExporter.writeReportHeader(sheet, styles, shopName,
                    "Inter-Location Stock Transfers", "All Recorded Transfers",
                    "Internal stock movements do not inflate sales revenue or GST.");

            String[] headers = {"Transfer #", "Source Location", "Destination Location", "Status", "Total Units", "Created By", "Notes"};
            Row hRow = sheet.createRow(r++);
            for (int i = 0; i < headers.length; i++) {
                Cell c = hRow.createCell(i);
                c.setCellValue(headers[i]);
                c.setCellStyle(styles.headerStyle);
            }
            for (var tr : rows) {
                long units = tr.getItems() != null
                        ? tr.getItems().stream().mapToLong(i -> i.getQuantity() != null ? i.getQuantity() : 0L).sum()
                        : 0L;
                Row row = sheet.createRow(r++);
                writeStringCell(row, 0, tr.getTransferNumber(), styles);
                writeStringCell(row, 1, tr.getSourceLocationName(), styles);
                writeStringCell(row, 2, tr.getDestinationLocationName(), styles);
                writeStringCell(row, 3, tr.getStatus(), styles);
                writeLongCell(row, 4, units, styles);
                writeStringCell(row, 5, tr.getCreatedBy(), styles);
                writeStringCell(row, 6, tr.getNotes() != null ? tr.getNotes() : "-", styles);
            }
            excelExporter.autoSizeColumns(sheet, headers.length);
            return excelExporter.toByteArray(workbook);
        } catch (IllegalArgumentException | IllegalStateException | AccessDeniedException e) {
            throw e;
        } catch (Exception e) {
            log.error("Failed to export stock transfers Excel", e);
            throw new RuntimeException("Could not generate stock transfers Excel export", e);
        }
    }

    public byte[] exportStockTransfersPdf(String tenantId, Long locationId, UserPrincipal principal) {
        securityEvaluator.validateExportAccess(tenantId, principal, "LOCATION_CONSOLIDATION");
        if (stockTransferService == null) {
            throw new IllegalStateException("StockTransferService is not configured");
        }
        Long effectiveLocId = resolveStaffExportLocation(tenantId, locationId, principal);
        List<com.footwear.saas.modules.locations.dto.LocationDtos.StockTransferDto> rows =
                stockTransferService.listTransfers(tenantId, effectiveLocId);
        validateRowLimit(rows.size(), "Stock Transfers");

        String shopName = getShopName(tenantId);
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4.rotate(), 30, 30, 40, 40);
            PdfWriter writer = PdfWriter.getInstance(doc, baos);
            writer.setPageEvent(new ReportPdfExporter.PdfHeaderFooter(shopName, "Stock Transfers", pdfExporter));
            doc.open();
            pdfExporter.addReportTitle(doc, shopName, "Inter-Location Stock Transfers", "All Recorded Transfers",
                    "Internal stock movements do not inflate sales revenue or GST.");

            PdfPTable table = new PdfPTable(6);
            table.setWidthPercentage(100);
            for (String h : List.of("Transfer #", "Source", "Destination", "Status", "Total Units", "Created By")) {
                table.addCell(pdfExporter.createHeaderCell(h));
            }
            boolean even = false;
            for (var tr : rows) {
                long units = tr.getItems() != null
                        ? tr.getItems().stream().mapToLong(i -> i.getQuantity() != null ? i.getQuantity() : 0L).sum()
                        : 0L;
                table.addCell(pdfExporter.createDataCell(tr.getTransferNumber(), Element.ALIGN_LEFT, even));
                table.addCell(pdfExporter.createDataCell(tr.getSourceLocationName(), Element.ALIGN_LEFT, even));
                table.addCell(pdfExporter.createDataCell(tr.getDestinationLocationName(), Element.ALIGN_LEFT, even));
                table.addCell(pdfExporter.createDataCell(tr.getStatus(), Element.ALIGN_LEFT, even));
                table.addCell(pdfExporter.createDataCell(String.valueOf(units), Element.ALIGN_RIGHT, even));
                table.addCell(pdfExporter.createDataCell(tr.getCreatedBy(), Element.ALIGN_LEFT, even));
                even = !even;
            }
            doc.add(table);
            doc.close();
            return baos.toByteArray();
        } catch (IllegalArgumentException | IllegalStateException | AccessDeniedException e) {
            throw e;
        } catch (Exception e) {
            log.error("Failed to export stock transfers PDF", e);
            throw new RuntimeException("Could not generate stock transfers PDF export", e);
        }
    }
}
