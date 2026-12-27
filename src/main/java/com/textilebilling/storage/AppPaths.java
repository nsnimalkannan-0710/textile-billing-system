package com.textilebilling.storage;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.CodeSource;

/**
 * Resolves and initializes predictable local application directories separate from the JAR.
 * Honors {@code -Dtextilebilling.home=<dir>} for testing or custom installations.
 */
public final class AppPaths {
    private final Path baseDir;
    private final Path dataDir;
    private final Path billsDir;
    private final Path backupsDir;
    private final Path logsDir;
    private final Path barcodesDir;

    public AppPaths(Path baseDir) {
        this.baseDir = baseDir.toAbsolutePath().normalize();
        this.dataDir = this.baseDir.resolve("data");
        this.billsDir = this.baseDir.resolve("bills");
        this.backupsDir = this.baseDir.resolve("backups");
        this.logsDir = this.baseDir.resolve("logs");
        this.barcodesDir = this.baseDir.resolve("barcodes");
    }

    public static AppPaths resolveDefault() {
        String override = System.getProperty("textilebilling.home");
        if (override != null && !override.isBlank()) {
            return new AppPaths(Paths.get(override.trim()));
        }
        try {
            CodeSource cs = AppPaths.class.getProtectionDomain().getCodeSource();
            if (cs != null && cs.getLocation() != null) {
                Path location = Paths.get(cs.getLocation().toURI());
                if (Files.isRegularFile(location) && location.toString().toLowerCase().endsWith(".jar")) {
                    Path parent = location.getParent();
                    if (parent != null) {
                        return new AppPaths(parent);
                    }
                }
            }
        } catch (URISyntaxException ignored) {
            // Fall through to working directory
        }
        return new AppPaths(Paths.get("."));
    }

    public void ensureDirectories() throws IOException {
        Files.createDirectories(baseDir);
        Files.createDirectories(dataDir);
        Files.createDirectories(billsDir);
        Files.createDirectories(backupsDir);
        Files.createDirectories(logsDir);
        Files.createDirectories(barcodesDir);
    }

    public Path getBaseDir() {
        return baseDir;
    }

    public Path getDataDir() {
        return dataDir;
    }

    public Path getBillsDir() {
        return billsDir;
    }

    public Path getBackupsDir() {
        return backupsDir;
    }

    public Path getLogsDir() {
        return logsDir;
    }

    public Path getBarcodesDir() {
        return barcodesDir;
    }

    public Path getProductsFile() {
        return dataDir.resolve("products.json");
    }

    public Path getInventoryFile() {
        return dataDir.resolve("inventory.json");
    }

    public Path getSalesFile() {
        return dataDir.resolve("sales.json");
    }

    public Path getSettingsFile() {
        return dataDir.resolve("settings.json");
    }

    public Path getLogFile() {
        return logsDir.resolve("app.log");
    }

    public Path getBillPdfFile(String invoiceNumber) {
        return billsDir.resolve(sanitizeFileName(invoiceNumber) + ".pdf");
    }

    public Path getBillJsonFile(String invoiceNumber) {
        return billsDir.resolve(sanitizeFileName(invoiceNumber) + ".json");
    }

    public Path getBarcodePngFile(String barcode) {
        return barcodesDir.resolve(sanitizeFileName(barcode) + ".png");
    }

    private static String sanitizeFileName(String raw) {
        if (raw == null || raw.isBlank()) {
            return "UNNAMED";
        }
        return raw.trim().replaceAll("[^A-Za-z0-9._-]", "_");
    }
}
