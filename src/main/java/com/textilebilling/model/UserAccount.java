package com.textilebilling.model;

/**
 * Local application user account stored with salted PBKDF2 password hash.
 */
public class UserAccount {
    private String userId;
    private String username;
    private String displayName;
    private String passwordHash;
    private String salt;
    private Role role = Role.ADMIN;
    private boolean active = true;
    private String securityQuestion;
    private String recoveryAnswerHash;
    private String recoveryAnswerSalt;
    private String recoveryCodeHash;
    private String recoveryCodeSalt;

    public UserAccount() {
    }

    public UserAccount(String userId, String username, String displayName,
                       String passwordHash, String salt, Role role, boolean active) {
        this.userId = userId;
        this.username = username;
        this.displayName = displayName;
        this.passwordHash = passwordHash;
        this.salt = salt;
        this.role = role;
        this.active = active;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getSalt() {
        return salt;
    }

    public void setSalt(String salt) {
        this.salt = salt;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public String getSecurityQuestion() {
        return securityQuestion;
    }

    public void setSecurityQuestion(String securityQuestion) {
        this.securityQuestion = securityQuestion;
    }

    public String getRecoveryAnswerHash() {
        return recoveryAnswerHash;
    }

    public void setRecoveryAnswerHash(String recoveryAnswerHash) {
        this.recoveryAnswerHash = recoveryAnswerHash;
    }

    public String getRecoveryAnswerSalt() {
        return recoveryAnswerSalt;
    }

    public void setRecoveryAnswerSalt(String recoveryAnswerSalt) {
        this.recoveryAnswerSalt = recoveryAnswerSalt;
    }

    public String getRecoveryCodeHash() {
        return recoveryCodeHash;
    }

    public void setRecoveryCodeHash(String recoveryCodeHash) {
        this.recoveryCodeHash = recoveryCodeHash;
    }

    public String getRecoveryCodeSalt() {
        return recoveryCodeSalt;
    }

    public void setRecoveryCodeSalt(String recoveryCodeSalt) {
        this.recoveryCodeSalt = recoveryCodeSalt;
    }
}
