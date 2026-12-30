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

    @Test
    void forgotPasswordWorksViaSecurityQuestionAndRecoveryCodeOffline() {
        AppContext ctx = new AppContext(new AppPaths(tempDir));
        assertFalse(ctx.getAuthService().hasSecurityQuestionConfigured());
        assertFalse(ctx.getAuthService().hasRecoveryCodeConfigured());

        // Require current password to configure recovery options
        assertThrows(IllegalArgumentException.class, () ->
                ctx.getAuthService().setSecurityRecovery("admin", "wrong", "City?", "Chennai"));

        ctx.getAuthService().setSecurityRecovery("admin", "admin123", "What city were you born in?", "Chennai");
        assertTrue(ctx.getAuthService().hasSecurityQuestionConfigured());
        assertEquals("What city were you born in?", ctx.getAuthService().getAdminSecurityQuestion());

        // Wrong answer rejected
        assertThrows(IllegalArgumentException.class, () ->
                ctx.getAuthService().resetAdminPasswordWithAnswer("Madurai", "newpass1"));

        // Case-insensitive + trimmed answer resets password cleanly
        ctx.getAuthService().resetAdminPasswordWithAnswer("  chennai ", "newpass1");
        ctx.getAuthService().lockAdmin();
        assertFalse(ctx.getAuthService().verifyAdminPassword("admin123"));
        assertTrue(ctx.getAuthService().verifyAdminPassword("newpass1"));

        // Generate recovery code
        String code1 = ctx.getAuthService().generateAndSaveRecoveryCode("admin", "newpass1");
        assertTrue(ctx.getAuthService().hasRecoveryCodeConfigured());
        assertTrue(code1.startsWith("TB-"));

        // Invalid code rejected
        assertThrows(IllegalArgumentException.class, () ->
                ctx.getAuthService().resetAdminPasswordWithRecoveryCode("TB-0000-0000-0000", "resetpass2"));

        // Valid code (case/hyphen-insensitive) resets password
        ctx.getAuthService().resetAdminPasswordWithRecoveryCode(code1.toLowerCase().replace("-", " "), "resetpass2");
        ctx.getAuthService().lockAdmin();
        assertTrue(ctx.getAuthService().verifyAdminPassword("resetpass2"));

        // Regenerating invalidates previous code
        String code2 = ctx.getAuthService().generateAndSaveRecoveryCode("admin", "resetpass2");
        assertNotEquals(code1, code2);
        assertThrows(IllegalArgumentException.class, () ->
                ctx.getAuthService().resetAdminPasswordWithRecoveryCode(code1, "otherpass"));
        ctx.getAuthService().resetAdminPasswordWithRecoveryCode(code2, "finalpass3");
        assertTrue(ctx.getAuthService().verifyAdminPassword("finalpass3"));
    }
}
