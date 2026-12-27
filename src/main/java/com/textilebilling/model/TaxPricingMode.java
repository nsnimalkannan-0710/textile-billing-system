package com.textilebilling.model;

/**
 * Defines whether listed retail prices already include GST or have GST added on top.
 */
public enum TaxPricingMode {
    EXCLUSIVE("Tax Exclusive (GST added on price)"),
    INCLUSIVE("Tax Inclusive (GST included in price)");

    private final String displayName;

    TaxPricingMode(String displayName) {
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
