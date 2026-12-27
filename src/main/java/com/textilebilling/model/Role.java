package com.textilebilling.model;

/**
 * User roles supported by the application.
 * Initially a single ADMIN account is created; CASHIER is supported for future separation.
 */
public enum Role {
    ADMIN("Administrator"),
    CASHIER("Cashier");

    private final String displayName;

    Role(String displayName) {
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
