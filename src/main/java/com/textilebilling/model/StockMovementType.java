package com.textilebilling.model;

/**
 * Types of stock movement recorded in inventory history.
 */
public enum StockMovementType {
    OPENING("Opening Stock"),
    PURCHASE("Stock Received"),
    SALE("Sale"),
    ADJUSTMENT_ADD("Adjustment (+)"),
    ADJUSTMENT_REMOVE("Adjustment (-)"),
    RETURN("Return"),
    CORRECTION("Stock Correction");

    private final String displayName;

    StockMovementType(String displayName) {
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
