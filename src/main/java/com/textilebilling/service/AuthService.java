package com.textilebilling.service;

import com.textilebilling.model.Role;
import com.textilebilling.model.ShopSettings;
import com.textilebilling.model.UserAccount;
import com.textilebilling.util.ValidationUtils;
import java.security.SecureRandom;
import java.util.Locale;
import java.util.Optional;

/**
 * Local authentication service supporting salted PBKDF2 passwords and future multi-role users.
 */
public class AuthService {
    private static final String RECOVERY_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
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
                updatePasswordHash(user, newPassword);
                settingsService.save(settings);
                return;
            }
        }
        throw new IllegalArgumentException("User account not found.");
    }

    public synchronized String getAdminSecurityQuestion() {
        UserAccount admin = findActiveAdmin();
        return admin != null ? ValidationUtils.safeTrim(admin.getSecurityQuestion()) : "";
    }

    public synchronized boolean hasSecurityQuestionConfigured() {
        UserAccount admin = findActiveAdmin();
        return admin != null
                && !ValidationUtils.isBlank(admin.getSecurityQuestion())
                && !ValidationUtils.isBlank(admin.getRecoveryAnswerHash())
                && !ValidationUtils.isBlank(admin.getRecoveryAnswerSalt());
    }

    public synchronized boolean hasRecoveryCodeConfigured() {
        UserAccount admin = findActiveAdmin();
        return admin != null
                && !ValidationUtils.isBlank(admin.getRecoveryCodeHash())
                && !ValidationUtils.isBlank(admin.getRecoveryCodeSalt());
    }

    public synchronized void setSecurityRecovery(String username, String currentPassword,
                                                 String question, String answer) {
        if (ValidationUtils.isBlank(question)) {
            throw new IllegalArgumentException("Security question cannot be blank.");
        }
        String normalizedAnswer = normalizeAnswer(answer);
        if (normalizedAnswer.length() < 2) {
            throw new IllegalArgumentException("Recovery answer must be at least 2 characters.");
        }
        ShopSettings settings = settingsService.getSettings();
        UserAccount user = findActiveByUsername(settings, username);
        if (user == null) {
            throw new IllegalArgumentException("User account not found.");
        }
        if (!ValidationUtils.verifyPassword(currentPassword, user.getPasswordHash(), user.getSalt())) {
            throw new IllegalArgumentException("Current password is incorrect.");
        }
        String salt = ValidationUtils.generateSalt();
        user.setSecurityQuestion(question.trim());
        user.setRecoveryAnswerSalt(salt);
        user.setRecoveryAnswerHash(ValidationUtils.hashPassword(normalizedAnswer, salt));
        settingsService.save(settings);
    }

    /**
     * Generates a fresh offline recovery code (TB-XXXX-XXXX-XXXX), saves only its salted PBKDF2 hash,
     * and returns the plain code once so the owner can store it safely.
     */
    public synchronized String generateAndSaveRecoveryCode(String username, String currentPassword) {
        ShopSettings settings = settingsService.getSettings();
        UserAccount user = findActiveByUsername(settings, username);
        if (user == null) {
            throw new IllegalArgumentException("User account not found.");
        }
        if (!ValidationUtils.verifyPassword(currentPassword, user.getPasswordHash(), user.getSalt())) {
            throw new IllegalArgumentException("Current password is incorrect.");
        }
        String plainCode = randomRecoveryCode();
        String salt = ValidationUtils.generateSalt();
        user.setRecoveryCodeSalt(salt);
        user.setRecoveryCodeHash(ValidationUtils.hashPassword(normalizeCode(plainCode), salt));
        settingsService.save(settings);
        return plainCode;
    }

    public synchronized void resetAdminPasswordWithAnswer(String answer, String newPassword) {
        validateNewPassword(newPassword);
        ShopSettings settings = settingsService.getSettings();
        UserAccount admin = findActiveAdmin(settings);
        if (admin == null || !hasSecurityQuestionConfigured()) {
            throw new IllegalStateException("No security question is configured for the admin account.");
        }
        String normalized = normalizeAnswer(answer);
        if (!ValidationUtils.verifyPassword(normalized, admin.getRecoveryAnswerHash(), admin.getRecoveryAnswerSalt())) {
            throw new IllegalArgumentException("Incorrect recovery answer.");
        }
        updatePasswordHash(admin, newPassword);
        settingsService.save(settings);
        this.currentUser = admin;
        this.adminUnlocked = true;
    }

    public synchronized void resetAdminPasswordWithRecoveryCode(String recoveryCode, String newPassword) {
        validateNewPassword(newPassword);
        ShopSettings settings = settingsService.getSettings();
        UserAccount admin = findActiveAdmin(settings);
        if (admin == null || !hasRecoveryCodeConfigured()) {
            throw new IllegalStateException("No recovery code has been generated for the admin account.");
        }
        String normalized = normalizeCode(recoveryCode);
        if (!ValidationUtils.verifyPassword(normalized, admin.getRecoveryCodeHash(), admin.getRecoveryCodeSalt())) {
            throw new IllegalArgumentException("Invalid recovery code.");
        }
        updatePasswordHash(admin, newPassword);
        settingsService.save(settings);
        this.currentUser = admin;
        this.adminUnlocked = true;
    }

    private static void validateNewPassword(String newPassword) {
        if (ValidationUtils.isBlank(newPassword) || newPassword.length() < 4) {
            throw new IllegalArgumentException("New password must be at least 4 characters long.");
        }
    }

    private static void updatePasswordHash(UserAccount user, String newPassword) {
        String newSalt = ValidationUtils.generateSalt();
        user.setSalt(newSalt);
        user.setPasswordHash(ValidationUtils.hashPassword(newPassword, newSalt));
    }

    private static String normalizeAnswer(String raw) {
        return ValidationUtils.safeTrim(raw).toLowerCase(Locale.ROOT);
    }

    private static String normalizeCode(String raw) {
        return ValidationUtils.safeTrim(raw).toUpperCase(Locale.ROOT).replaceAll("[\\s-]+", "");
    }

    private static String randomRecoveryCode() {
        StringBuilder sb = new StringBuilder("TB-");
        for (int g = 0; g < 3; g++) {
            if (g > 0) {
                sb.append('-');
            }
            for (int i = 0; i < 4; i++) {
                sb.append(RECOVERY_ALPHABET.charAt(SECURE_RANDOM.nextInt(RECOVERY_ALPHABET.length())));
            }
        }
        return sb.toString();
    }

    private UserAccount findActiveAdmin() {
        return findActiveAdmin(settingsService.getSettings());
    }

    private UserAccount findActiveAdmin(ShopSettings settings) {
        for (UserAccount user : settings.getUsers()) {
            if (user.isActive() && user.getRole() == Role.ADMIN) {
                return user;
            }
        }
        return null;
    }

    private UserAccount findActiveByUsername(ShopSettings settings, String username) {
        if (ValidationUtils.isBlank(username)) {
            return null;
        }
        for (UserAccount user : settings.getUsers()) {
            if (user.isActive() && user.getUsername() != null
                    && user.getUsername().equalsIgnoreCase(username.trim())) {
                return user;
            }
        }
        return null;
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
