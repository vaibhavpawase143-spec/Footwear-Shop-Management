package com.footwear.saas.modules.reports.dto;

public enum CustomReportMetric {
    INVOICE_COUNT("Completed Invoice Count", "Count of distinct completed non-cancelled invoices per group (non-additive across overlapping groups)"),
    GROSS_BILLING("Gross Billing Amount", "Total gross merchandise value before discounts and tax"),
    DISCOUNT_AMOUNT("Discounts", "Total invoice-level and line-item discounts on sales"),
    NET_BILLING("Net Billing Amount", "Total invoice net billing amount (subtotal - total discounts + tax)"),
    TAXABLE_VALUE("Taxable Sales Value", "Net sales value subject to GST (subtotal - total discounts)"),
    TAX_AMOUNT("Output GST", "Total output GST collected"),
    COLLECTIONS("Immediate Collections", "Actual payments collected at checkout"),
    DUE_AMOUNT("Outstanding Due Amount", "Remaining credit / udhari balance on sales"),
    UNITS_SOLD("Units Sold", "Total physical footwear units sold"),
    ITEM_DISCOUNT_AMOUNT("Line-Item Discounts", "Line-item discounts on merchandise (excludes invoice-level overall discounts)"),
    ITEM_NET_SALES("Net Item Sales (Pre-Tax)", "Line-item net total before invoice-level discounts and GST");

    private final String displayName;
    private final String description;

    CustomReportMetric(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }

    public static CustomReportMetric fromString(String value) {
        if (value == null) return null;
        for (CustomReportMetric m : values()) {
            if (m.name().equalsIgnoreCase(value.trim())) {
                return m;
            }
        }
        throw new IllegalArgumentException("Unsupported report metric: " + value + ". Allowed: [INVOICE_COUNT, GROSS_BILLING, DISCOUNT_AMOUNT, NET_BILLING, TAXABLE_VALUE, TAX_AMOUNT, COLLECTIONS, DUE_AMOUNT, UNITS_SOLD, ITEM_DISCOUNT_AMOUNT, ITEM_NET_SALES]");
    }
}
