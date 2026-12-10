package com.footwear.saas.modules.reports.dto;

public enum DateGroupingInterval {
    DAY("YYYY-MM-DD", "Daily"),
    MONTH("YYYY-MM", "Monthly"),
    YEAR("YYYY", "Yearly");

    private final String formatPattern;
    private final String displayName;

    DateGroupingInterval(String formatPattern, String displayName) {
        this.formatPattern = formatPattern;
        this.displayName = displayName;
    }

    public String getFormatPattern() {
        return formatPattern;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static DateGroupingInterval fromString(String value) {
        if (value == null || value.isBlank()) return DAY;
        for (DateGroupingInterval interval : values()) {
            if (interval.name().equalsIgnoreCase(value.trim())) {
                return interval;
            }
        }
        return DAY;
    }
}
