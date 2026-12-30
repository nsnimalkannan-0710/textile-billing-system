package com.textilebilling;

import static org.junit.jupiter.api.Assertions.*;

import com.textilebilling.model.ShopSettings;
import com.textilebilling.service.AppContext;
import com.textilebilling.storage.AppPaths;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AuthAndAdminLockTest {

    @TempDir
    Path tempDir;

    @Test
    void adminLockStartsLockedUnlocksWithValidPasswordAndRelocks() {
        AppContext ctx = new AppContext(new AppPaths(tempDir));
        ShopSettings s = ctx.getSettingsService().getSettings();
        assertTrue(s.isCashierLockEnabled());
        assertEquals(5, s.getAutoLockMinutes());

        // Starts locked in billing-only mode
        assertFalse(ctx.getAuthService().isAdminUnlocked());

        // Wrong or blank passwords keep it locked
        assertFalse(ctx.getAuthService().verifyAdminPassword(""));
        assertFalse(ctx.getAuthService().verifyAdminPassword("wrongpass"));
        assertFalse(ctx.getAuthService().isAdminUnlocked());

        // Default admin password unlocks admin mode
        assertTrue(ctx.getAuthService().verifyAdminPassword("admin123"));
        assertTrue(ctx.getAuthService().isAdminUnlocked());

        // Manual lock returns to locked state
        ctx.getAuthService().lockAdmin();
        assertFalse(ctx.getAuthService().isAdminUnlocked());

        // Changing password invalidates old password and enables new one
        ctx.getAuthService().changePassword("admin", "admin123", "shop9999");
        assertFalse(ctx.getAuthService().verifyAdminPassword("admin123"));
        assertTrue(ctx.getAuthService().verifyAdminPassword("shop9999"));
        assertTrue(ctx.getAuthService().isAdminUnlocked());
    }

    @Test
    void lockSettingsPersistAcrossReload() {
        AppContext ctx = new AppContext(new AppPaths(tempDir));
        ShopSettings s = ctx.getSettingsService().getSettings();
        s.setCashierLockEnabled(false);
        s.setAutoLockMinutes(10);
        ctx.getSettingsService().save(s);

        AppContext reloaded = new AppContext(new AppPaths(tempDir));
        assertFalse(reloaded.getSettingsService().getSettings().isCashierLockEnabled());
        assertEquals(10, reloaded.getSettingsService().getSettings().getAutoLockMinutes());
    }
}
