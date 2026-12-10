package com.footwear.saas.modules.reports.export;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

@Component
public class ReportExcelExporter {

    private static final ZoneId ASIA_KOLKATA = ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("dd-MMM-yyyy HH:mm:ss")
            .withZone(ASIA_KOLKATA);
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd-MMM-yyyy")
            .withZone(ASIA_KOLKATA);

    public static class Styles {
        public CellStyle titleStyle;
        public CellStyle subtitleStyle;
        public CellStyle noticeStyle;
        public CellStyle headerStyle;
        public CellStyle stringStyle;
        public CellStyle dateStyle;
        public CellStyle integerStyle;
        public CellStyle currencyStyle;
        public CellStyle boldTotalCurrencyStyle;
        public CellStyle boldTotalIntegerStyle;
        public CellStyle boldTotalStringStyle;
    }

    public Styles createStyles(Workbook workbook) {
        Styles styles = new Styles();
        DataFormat df = workbook.createDataFormat();

        // 1. Title Style
        styles.titleStyle = workbook.createCellStyle();
        Font titleFont = workbook.createFont();
        titleFont.setBold(true);
        titleFont.setFontHeightInPoints((short) 16);
        titleFont.setColor(IndexedColors.DARK_BLUE.getIndex());
        styles.titleStyle.setFont(titleFont);

        // 2. Subtitle Style
        styles.subtitleStyle = workbook.createCellStyle();
        Font subFont = workbook.createFont();
        subFont.setFontHeightInPoints((short) 10);
        subFont.setColor(IndexedColors.GREY_50_PERCENT.getIndex());
        styles.subtitleStyle.setFont(subFont);

        // 3. Notice / Disclaimer Style
        styles.noticeStyle = workbook.createCellStyle();
        Font noticeFont = workbook.createFont();
        noticeFont.setItalic(true);
        noticeFont.setFontHeightInPoints((short) 9);
        noticeFont.setColor(IndexedColors.DARK_RED.getIndex());
        styles.noticeStyle.setFont(noticeFont);

        // 4. Header Style
        styles.headerStyle = workbook.createCellStyle();
        Font headerFont = workbook.createFont();
        headerFont.setBold(true);
        headerFont.setFontHeightInPoints((short) 10);
        headerFont.setColor(IndexedColors.WHITE.getIndex());
        styles.headerStyle.setFont(headerFont);
        styles.headerStyle.setFillForegroundColor(IndexedColors.ROYAL_BLUE.getIndex());
        styles.headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        styles.headerStyle.setAlignment(HorizontalAlignment.CENTER);
        styles.headerStyle.setVerticalAlignment(VerticalAlignment.CENTER);
        styles.headerStyle.setBorderBottom(BorderStyle.THIN);
        styles.headerStyle.setBorderTop(BorderStyle.THIN);
        styles.headerStyle.setBorderLeft(BorderStyle.THIN);
        styles.headerStyle.setBorderRight(BorderStyle.THIN);

        // 5. Data String Style
        styles.stringStyle = workbook.createCellStyle();
        Font dataFont = workbook.createFont();
        dataFont.setFontHeightInPoints((short) 10);
        styles.stringStyle.setFont(dataFont);
        styles.stringStyle.setBorderBottom(BorderStyle.HAIR);
        styles.stringStyle.setBorderTop(BorderStyle.HAIR);
        styles.stringStyle.setBorderLeft(BorderStyle.HAIR);
        styles.stringStyle.setBorderRight(BorderStyle.HAIR);

        // 6. Date Style
        styles.dateStyle = workbook.createCellStyle();
        styles.dateStyle.cloneStyleFrom(styles.stringStyle);
        styles.dateStyle.setAlignment(HorizontalAlignment.CENTER);

        // 7. Integer Style
        styles.integerStyle = workbook.createCellStyle();
        styles.integerStyle.cloneStyleFrom(styles.stringStyle);
        styles.integerStyle.setDataFormat(df.getFormat("#,##0"));
        styles.integerStyle.setAlignment(HorizontalAlignment.RIGHT);

        // 8. Currency Style (INR)
        styles.currencyStyle = workbook.createCellStyle();
        styles.currencyStyle.cloneStyleFrom(styles.stringStyle);
        styles.currencyStyle.setDataFormat(df.getFormat("₹#,##0.00;[Red](₹#,##0.00);₹0.00"));
        styles.currencyStyle.setAlignment(HorizontalAlignment.RIGHT);

        // 9. Bold Total Styles
        Font boldFont = workbook.createFont();
        boldFont.setBold(true);
        boldFont.setFontHeightInPoints((short) 10);

        styles.boldTotalStringStyle = workbook.createCellStyle();
        styles.boldTotalStringStyle.setFont(boldFont);
        styles.boldTotalStringStyle.setBorderTop(BorderStyle.THIN);
        styles.boldTotalStringStyle.setBorderBottom(BorderStyle.DOUBLE);

        styles.boldTotalCurrencyStyle = workbook.createCellStyle();
        styles.boldTotalCurrencyStyle.setFont(boldFont);
        styles.boldTotalCurrencyStyle.setDataFormat(df.getFormat("₹#,##0.00;[Red](₹#,##0.00);₹0.00"));
        styles.boldTotalCurrencyStyle.setAlignment(HorizontalAlignment.RIGHT);
        styles.boldTotalCurrencyStyle.setBorderTop(BorderStyle.THIN);
        styles.boldTotalCurrencyStyle.setBorderBottom(BorderStyle.DOUBLE);

        styles.boldTotalIntegerStyle = workbook.createCellStyle();
        styles.boldTotalIntegerStyle.setFont(boldFont);
        styles.boldTotalIntegerStyle.setDataFormat(df.getFormat("#,##0"));
        styles.boldTotalIntegerStyle.setAlignment(HorizontalAlignment.RIGHT);
        styles.boldTotalIntegerStyle.setBorderTop(BorderStyle.THIN);
        styles.boldTotalIntegerStyle.setBorderBottom(BorderStyle.DOUBLE);

        return styles;
    }

    public static String sanitize(String input) {
        if (input == null || input.isEmpty()) return "";
        // Check for raw leading control characters: \t, \r, \n
        char firstChar = input.charAt(0);
        if (firstChar == '\t' || firstChar == '\r' || firstChar == '\n') {
            return "'" + input;
        }

        // Strip leading whitespace/control characters to check if substantive content starts with a formula trigger
        String stripped = input.stripLeading();
        if (!stripped.isEmpty()) {
            char strippedFirst = stripped.charAt(0);
            if (strippedFirst == '=' || strippedFirst == '+' || strippedFirst == '-' || strippedFirst == '@') {
                return "'" + input;
            }
        }
        return input;
    }

    public int writeReportHeader(Sheet sheet, Styles styles, String shopName, String reportTitle, String period, String notice) {
        int rowIdx = 0;

        // Row 0: Shop Name & Title
        Row r0 = sheet.createRow(rowIdx++);
        Cell c0 = r0.createCell(0);
        c0.setCellValue(sanitize(shopName != null ? shopName + " — " + reportTitle : reportTitle));
        c0.setCellStyle(styles.titleStyle);

        // Row 1: Period and Generated Date
        Row r1 = sheet.createRow(rowIdx++);
        Cell c1 = r1.createCell(0);
        String genTime = DATE_TIME_FORMATTER.format(Instant.now());
        c1.setCellValue("Report Period: " + (period != null ? period : "All Time") + "  |  Generated At: " + genTime + " IST");
        c1.setCellStyle(styles.subtitleStyle);

        // Row 2: Notice / Disclaimer (if any)
        if (notice != null && !notice.isBlank()) {
            Row r2 = sheet.createRow(rowIdx++);
            Cell c2 = r2.createCell(0);
            c2.setCellValue("Notice: " + sanitize(notice));
            c2.setCellStyle(styles.noticeStyle);
        }

        // Empty separator row
        sheet.createRow(rowIdx++);
        return rowIdx;
    }

    public void autoSizeColumns(Sheet sheet, int colCount) {
        int lastRow = sheet.getLastRowNum();
        // For large sheets (> 200 rows), avoid expensive AWT FontMetrics evaluation on every row
        if (lastRow > 200) {
            for (int i = 0; i < colCount; i++) {
                sheet.setColumnWidth(i, 5000); // Set clean standard column width (~18 characters)
            }
            return;
        }

        for (int i = 0; i < colCount; i++) {
            sheet.autoSizeColumn(i);
            int currentWidth = sheet.getColumnWidth(i);
            // Minimum 3500, maximum 15000 (character units in POI)
            if (currentWidth < 3500) {
                sheet.setColumnWidth(i, 3500);
            } else if (currentWidth > 15000) {
                sheet.setColumnWidth(i, 15000);
            }
        }
    }

    public byte[] toByteArray(Workbook workbook) throws IOException {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            workbook.write(baos);
            return baos.toByteArray();
        } finally {
            workbook.close();
        }
    }
}
