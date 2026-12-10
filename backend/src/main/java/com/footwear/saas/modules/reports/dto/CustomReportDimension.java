package com.footwear.saas.modules.reports.dto;

public enum CustomReportDimension {
    DATE("Date"),
    SALESPERSON("Salesperson"),
    BRAND("Brand"),
    CATEGORY("Category"),
    PAYMENT_MODE("Payment Mode"),
    LOCATION("Location");

    private final String displayName;

    CustomReportDimension(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static CustomReportDimension fromString(String value) {
        if (value == null) return null;
        for (CustomReportDimension d : values()) {
            if (d.name().equalsIgnoreCase(value.trim())) {
                return d;
            }
        }
        throw new IllegalArgumentException("Unsupported report dimension: " + value + ". Allowed: [DATE, SALESPERSON, BRAND, CATEGORY, PAYMENT_MODE, LOCATION]");
    }
}
