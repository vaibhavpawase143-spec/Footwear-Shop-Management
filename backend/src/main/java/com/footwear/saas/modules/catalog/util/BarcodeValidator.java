package com.footwear.saas.modules.catalog.util;

import org.springframework.util.StringUtils;

/**
 * Utility for validating retail footwear barcode formats:
 * - EAN-13: 13 digits with standard modulo-10 checksum
 * - UPC-A: 12 digits with standard modulo-10 checksum
 * - Code-128: Alphanumeric printable ASCII characters (length 1 to 80)
 */
public final class BarcodeValidator {

    private BarcodeValidator() {}

    /**
     * Validates a barcode string against supported retail formats:
     * - EAN-13 (13 digits with valid modulo-10 checksum)
     * - UPC-A (12 digits with valid modulo-10 checksum)
     * - Code-128 (printable ASCII, 1 to 80 characters)
     *
     * @param barcode the barcode string to validate
     * @return true if barcode conforms to supported formats and checksums
     */
    public static boolean isValid(String barcode) {
        if (!StringUtils.hasText(barcode)) {
            return false;
        }
        String trimmed = barcode.trim();
        if (trimmed.length() > 80) {
            return false;
        }

        // 1. 13 numeric digits -> EAN-13 with checksum
        if (trimmed.matches("^\\d{13}$")) {
            return isValidEan13(trimmed);
        }

        // 2. 12 numeric digits -> UPC-A with checksum
        if (trimmed.matches("^\\d{12}$")) {
            return isValidUpcA(trimmed);
        }

        // 3. Code-128: Alphanumeric and standard barcode characters (ASCII 32 to 126, no leading/trailing control chars)
        // Does not apply fixed-length numeric restriction
        if (trimmed.matches("^[A-Za-z0-9\\-_./]{1,80}$")) {
            return true;
        }

        return false;
    }

    /**
     * Validates an EAN-13 barcode using the standard modulo-10 weighting algorithm:
     * - Odd indices (1st, 3rd, 5th... 0-indexed: 0, 2, 4...) multiplied by 1
     * - Even indices (2nd, 4th, 6th... 0-indexed: 1, 3, 5...) multiplied by 3
     * - Check digit is (10 - (sum % 10)) % 10
     */
    public static boolean isValidEan13(String barcode) {
        if (barcode == null || barcode.length() != 13 || !barcode.matches("^\\d{13}$")) {
            return false;
        }
        int sum = 0;
        for (int i = 0; i < 12; i++) {
            int digit = Character.getNumericValue(barcode.charAt(i));
            sum += (i % 2 == 0) ? digit : digit * 3;
        }
        int checksum = (10 - (sum % 10)) % 10;
        int checkDigit = Character.getNumericValue(barcode.charAt(12));
        return checksum == checkDigit;
    }

    /**
     * Validates a UPC-A barcode using the standard modulo-10 weighting algorithm:
     * - Odd indices (1st, 3rd, 5th... 0-indexed: 0, 2, 4...) multiplied by 3
     * - Even indices (2nd, 4th, 6th... 0-indexed: 1, 3, 5...) multiplied by 1
     * - Check digit is (10 - (sum % 10)) % 10
     */
    public static boolean isValidUpcA(String barcode) {
        if (barcode == null || barcode.length() != 12 || !barcode.matches("^\\d{12}$")) {
            return false;
        }
        int sum = 0;
        for (int i = 0; i < 11; i++) {
            int digit = Character.getNumericValue(barcode.charAt(i));
            sum += (i % 2 == 0) ? digit * 3 : digit;
        }
        int checksum = (10 - (sum % 10)) % 10;
        int checkDigit = Character.getNumericValue(barcode.charAt(11));
        return checksum == checkDigit;
    }
}

