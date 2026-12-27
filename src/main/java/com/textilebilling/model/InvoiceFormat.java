package com.textilebilling.model;

/**
 * Supported invoice output formats.
 */
public enum InvoiceFormat {
    A4_PDF("A4 PDF Invoice"),
    THERMAL_80MM("Thermal Receipt (80mm)"),
    THERMAL_58MM("Thermal Receipt (58mm)");

    private final String displayName;

    InvoiceFormat(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
