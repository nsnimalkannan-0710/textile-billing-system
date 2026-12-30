package com.textilebilling.service;

import com.textilebilling.model.Role;
import com.textilebilling.model.ShopSettings;
import com.textilebilling.model.UserAccount;
import com.textilebilling.util.ValidationUtils;
import java.util.Optional;

/**
 * Local authentication service supporting salted PBKDF2 passwords and future multi-role users.
 */
public class AuthService {
    private final SettingsService settingsService;
    private UserAccount currentUser;
    private boolean adminUnlocked;

    public AuthService(SettingsService settingsService) {
        this.settingsService = settingsService;
        // Default session user when login prompt is disabled
        this.currentUser = findDefaultUser();
        this.adminUnlocked = false;
    }

    public synchronized UserAccount getCurrentUser() {
        if (currentUser == null) {
            currentUser = findDefaultUser();
        }
        return currentUser;
    }

    public synchronized String getCurrentDisplayName() {
        UserAccount user = getCurrentUser();
        return user != null && !ValidationUtils.isBlank(user.getDisplayName())
                ? user.getDisplayName()
                : "Admin";
    }

    public synchronized boolean isAdmin() {
        UserAccount user = getCurrentUser();
        return user == null || user.getRole() == Role.ADMIN;
    }

    public synchronized boolean isAdminUnlocked() {
        return adminUnlocked;
    }

    public synchronized void lockAdmin() {
        this.adminUnlocked = false;
    }

    /**
     * Verifies an administrator password against active ADMIN accounts to unlock protected sections.
     */
    public synchronized boolean verifyAdminPassword(String rawPassword) {
        if (rawPassword == null || rawPassword.isEmpty()) {
            return false;
        }
        ShopSettings settings = settingsService.getSettings();
        for (UserAccount user : settings.getUsers()) {
            if (user.isActive()
                    && user.getRole() == Role.ADMIN
                    && ValidationUtils.verifyPassword(rawPassword, user.getPasswordHash(), user.getSalt())) {
                this.currentUser = user;
                this.adminUnlocked = true;
                return true;
            }
        }
        return false;
    }

    public synchronized Optional<UserAccount> authenticate(String username, String rawPassword) {
        if (ValidationUtils.isBlank(username) || rawPassword == null) {
            return Optional.empty();
        }
        String target = username.trim().toLowerCase();
        ShopSettings settings = settingsService.getSettings();
        for (UserAccount user : settings.getUsers()) {
            if (user.isActive()
                    && user.getUsername() != null
                    && user.getUsername().trim().toLowerCase().equals(target)
                    && ValidationUtils.verifyPassword(rawPassword, user.getPasswordHash(), user.getSalt())) {
                this.currentUser = user;
                this.adminUnlocked = (user.getRole() == Role.ADMIN);
                return Optional.of(user);
            }
        }
        return Optional.empty();
    }

    public synchronized void changePassword(String username, String currentPassword, String newPassword) {
        if (ValidationUtils.isBlank(newPassword) || newPassword.length() < 4) {
            throw new IllegalArgumentException("New password must be at least 4 characters long.");
        }
        ShopSettings settings = settingsService.getSettings();
        for (UserAccount user : settings.getUsers()) {
            if (user.getUsername() != null && user.getUsername().equalsIgnoreCase(username.trim())) {
                if (!ValidationUtils.verifyPassword(currentPassword, user.getPasswordHash(), user.getSalt())) {
                    throw new IllegalArgumentException("Current password is incorrect.");
                }
                String newSalt = ValidationUtils.generateSalt();
                user.setSalt(newSalt);
                user.setPasswordHash(ValidationUtils.hashPassword(newPassword, newSalt));
                settingsService.save(settings);
                return;
            }
        }
        throw new IllegalArgumentException("User account not found.");
    }

    private UserAccount findDefaultUser() {
        for (UserAccount user : settingsService.getSettings().getUsers()) {
            if (user.isActive()) {
                return user;
            }
        }
        return null;
    }
}
