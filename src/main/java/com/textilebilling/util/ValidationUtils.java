package com.textilebilling.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.Locale;
import java.util.UUID;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Centralized validation, normalization, formatting, ID generation, and password hashing utilities.
 */
public final class ValidationUtils {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int PBKDF2_ITERATIONS = 100_000;
    private static final int HASH_BITS = 256;

    public static final DateTimeFormatter DATE_TIME_FMT = DateTimeFormatter.ofPattern("dd-MMM-yyyy HH:mm");
    public static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd-MMM-yyyy");
    public static final DateTimeFormatter FILE_TIMESTAMP_FMT = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    private ValidationUtils() {
    }

    public static String newId(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
    }

    public static String normalizeBarcode(String raw) {
        if (raw == null) {
            return "";
        }
        // Remove invisible CR/LF/tabs that some USB HID scanners append
        return raw.replace("\r", "").replace("\n", "").replace("\t", "").trim();
    }

    public static String barcodeKey(String raw) {
        return normalizeBarcode(raw).toUpperCase(Locale.ROOT);
    }

    public static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    public static String safeTrim(String s) {
        return s == null ? "" : s.trim();
    }

    public static BigDecimal parseNonNegativeDecimal(String raw, String fieldName) {
        String text = safeTrim(raw).replace(",", "");
        if (text.isEmpty()) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        try {
            BigDecimal value = new BigDecimal(text);
            if (value.compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException(fieldName + " cannot be negative.");
            }
            return value.setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(fieldName + " must be a valid number.");
        }
    }

    public static BigDecimal parsePercentage(String raw, String fieldName) {
        BigDecimal value = parseNonNegativeDecimal(raw, fieldName);
        if (value.compareTo(new BigDecimal("100")) > 0) {
            throw new IllegalArgumentException(fieldName + " cannot exceed 100%.");
        }
        return value;
    }

    public static int parseNonNegativeInt(String raw, String fieldName) {
        String text = safeTrim(raw);
        if (text.isEmpty()) {
            return 0;
        }
        try {
            int value = Integer.parseInt(text);
            if (value < 0) {
                throw new IllegalArgumentException(fieldName + " cannot be negative.");
            }
            return value;
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(fieldName + " must be a whole number.");
        }
    }

    public static int parsePositiveInt(String raw, String fieldName) {
        int value = parseNonNegativeInt(raw, fieldName);
        if (value <= 0) {
            throw new IllegalArgumentException(fieldName + " must be greater than zero.");
        }
        return value;
    }

    public static String formatMoney(BigDecimal value, String currencySymbol) {
        BigDecimal safe = value != null ? value.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance(Locale.US);
        DecimalFormat df = new DecimalFormat("#,##0.00", symbols);
        String prefix = isBlank(currencySymbol) ? "" : currencySymbol.trim() + " ";
        return prefix + df.format(safe);
    }

    public static String formatPlainMoney(BigDecimal value) {
        BigDecimal safe = value != null ? value.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance(Locale.US);
        DecimalFormat df = new DecimalFormat("0.00", symbols);
        return df.format(safe);
    }

    public static String formatInvoiceNumber(String prefix, int number) {
        String cleanPrefix = prefix != null ? prefix.trim() : "BILL-";
        return String.format(Locale.ROOT, "%s%06d", cleanPrefix, number);
    }

    public static String generateSalt() {
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        return Base64.getEncoder().encodeToString(salt);
    }

    public static String hashPassword(String password, String base64Salt) {
        if (password == null) {
            throw new IllegalArgumentException("Password cannot be null.");
        }
        try {
            byte[] salt = Base64.getDecoder().decode(base64Salt);
            PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, HASH_BITS);
            SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            byte[] hash = factory.generateSecret(spec).getEncoded();
            spec.clearPassword();
            return Base64.getEncoder().encodeToString(hash);
        } catch (NoSuchAlgorithmException | InvalidKeySpecException e) {
            throw new IllegalStateException("Unable to hash password.", e);
        }
    }

    public static boolean verifyPassword(String rawPassword, String storedHash, String base64Salt) {
        if (rawPassword == null || storedHash == null || base64Salt == null) {
            return false;
        }
        String candidate = hashPassword(rawPassword, base64Salt);
        byte[] a = candidate.getBytes(StandardCharsets.UTF_8);
        byte[] b = storedHash.getBytes(StandardCharsets.UTF_8);
        if (a.length != b.length) {
            return false;
        }
        int diff = 0;
        for (int i = 0; i < a.length; i++) {
            diff |= a[i] ^ b[i];
        }
        return diff == 0;
    }

    /**
     * Generates a valid EAN-13 style numeric barcode string using a 12-digit body + checksum digit.
     */
    public static String generateEan13Barcode(String prefix3Digits) {
        String prefix = (prefix3Digits != null && prefix3Digits.matches("\\d{3}")) ? prefix3Digits : "890";
        StringBuilder body = new StringBuilder(prefix);
        for (int i = 0; i < 9; i++) {
            body.append(RANDOM.nextInt(10));
        }
        int sum = 0;
        for (int i = 0; i < 12; i++) {
            int digit = body.charAt(i) - '0';
            sum += (i % 2 == 0) ? digit : digit * 3;
        }
        int checkDigit = (10 - (sum % 10)) % 10;
        body.append(checkDigit);
        return body.toString();
    }
}
