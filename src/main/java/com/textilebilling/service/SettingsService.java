package com.textilebilling.service;

import com.textilebilling.model.Role;
import com.textilebilling.model.ShopSettings;
import com.textilebilling.model.UserAccount;
import com.textilebilling.storage.AppPaths;
import com.textilebilling.storage.JsonStorage;
import com.textilebilling.util.ValidationUtils;

/**
 * Loads, validates, and persists shop, tax, invoice, and backup settings.
 */
public class SettingsService {
    private final AppPaths paths;
    private final JsonStorage storage;
    private ShopSettings settings;

    public SettingsService(AppPaths paths, JsonStorage storage) {
        this.paths = paths;
        this.storage = storage;
        reload();
    }

    public synchronized void reload() {
        this.settings = storage.readOrCreate(paths.getSettingsFile(), ShopSettings.class, this::createDefaultSettings);
        if (this.settings.getUsers().isEmpty()) {
            this.settings.getUsers().add(createDefaultAdmin());
            save(this.settings);
        }
    }

    private ShopSettings createDefaultSettings() {
        ShopSettings defaults = new ShopSettings();
        defaults.getUsers().add(createDefaultAdmin());
        return defaults;
    }

    private UserAccount createDefaultAdmin() {
        String salt = ValidationUtils.generateSalt();
        String hash = ValidationUtils.hashPassword("admin123", salt);
        return new UserAccount(
                ValidationUtils.newId("USR"),
                "admin",
                "Shop Administrator",
                hash,
                salt,
                Role.ADMIN,
                true
        );
    }

    public synchronized ShopSettings getSettings() {
        return settings;
    }

    public synchronized void save(ShopSettings updated) {
        if (updated == null) {
            throw new IllegalArgumentException("Settings cannot be null.");
        }
        if (ValidationUtils.isBlank(updated.getShopName())) {
            throw new IllegalArgumentException("Shop name is required.");
        }
        if (ValidationUtils.isBlank(updated.getInvoicePrefix())) {
            updated.setInvoicePrefix("BILL-");
        }
        updated.setNextInvoiceNumber(Math.max(1, updated.getNextInvoiceNumber()));
        updated.setDefaultLowStockThreshold(Math.max(0, updated.getDefaultLowStockThreshold()));
        storage.writeAtomic(paths.getSettingsFile(), updated);
        this.settings = updated;
    }

    public synchronized String allocateNextInvoiceNumber(java.util.function.Predicate<String> alreadyExists) {
        int next = settings.getNextInvoiceNumber();
        String candidate = ValidationUtils.formatInvoiceNumber(settings.getInvoicePrefix(), next);
        while (alreadyExists != null && alreadyExists.test(candidate)) {
            next++;
            candidate = ValidationUtils.formatInvoiceNumber(settings.getInvoicePrefix(), next);
        }
        settings.setNextInvoiceNumber(next + 1);
        storage.writeAtomic(paths.getSettingsFile(), settings);
        return candidate;
    }
}
