package com.textilebilling.storage;

import com.textilebilling.model.ShopSettings;
import com.textilebilling.util.ValidationUtils;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Manages manual and automatic ZIP backups of shop data with full JSON validation before restore.
 */
public class BackupService {
    private static final String[] REQUIRED_DATA_FILES = {
            "products.json",
            "inventory.json",
            "sales.json",
            "settings.json"
    };

    private final AppPaths paths;
    private final JsonStorage storage;
    private final AppLogger logger;

    public BackupService(AppPaths paths, JsonStorage storage, AppLogger logger) {
        this.paths = paths;
        this.storage = storage;
        this.logger = logger;
    }

    public static class BackupInfo {
        private final Path file;
        private final String fileName;
        private final long sizeBytes;
        private final LocalDateTime createdAt;
        private final String type;

        public BackupInfo(Path file, long sizeBytes, LocalDateTime createdAt, String type) {
            this.file = file;
            this.fileName = file.getFileName().toString();
            this.sizeBytes = sizeBytes;
            this.createdAt = createdAt;
            this.type = type;
        }

        public Path getFile() {
            return file;
        }

        public String getFileName() {
            return fileName;
        }

        public long getSizeBytes() {
            return sizeBytes;
        }

        public LocalDateTime getCreatedAt() {
            return createdAt;
        }

        public String getType() {
            return type;
        }
    }

    public synchronized Path createBackup(String reason, int maxAutoBackupsToKeep) {
        try {
            Files.createDirectories(paths.getBackupsDir());
            String safeReason = (reason == null || reason.isBlank()) ? "manual"
                    : reason.toLowerCase().replaceAll("[^a-z0-9_-]", "_");
            String ts = ValidationUtils.FILE_TIMESTAMP_FMT.format(LocalDateTime.now());
            Path zipFile = paths.getBackupsDir().resolve("backup_" + safeReason + "_" + ts + ".zip");
            int suffix = 1;
            while (Files.exists(zipFile)) {
                zipFile = paths.getBackupsDir().resolve("backup_" + safeReason + "_" + ts + "_" + suffix + ".zip");
                suffix++;
            }

            Path tempZip = zipFile.resolveSibling(zipFile.getFileName().toString() + ".tmp");
            try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(tempZip))) {
                for (String name : REQUIRED_DATA_FILES) {
                    Path src = paths.getDataDir().resolve(name);
                    if (Files.exists(src)) {
                        addZipEntry(zos, "data/" + name, Files.readAllBytes(src));
                    }
                }
                if (Files.isDirectory(paths.getBillsDir())) {
                    try (Stream<Path> stream = Files.list(paths.getBillsDir())) {
                        stream.filter(p -> p.getFileName().toString().toLowerCase().endsWith(".json"))
                                .forEach(p -> {
                                    try {
                                        addZipEntry(zos, "bills/" + p.getFileName().toString(), Files.readAllBytes(p));
                                    } catch (IOException ex) {
                                        throw new StorageException("Failed reading bill snapshot for backup: " + p, ex);
                                    }
                                });
                    }
                }
            }

            Files.move(tempZip, zipFile, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            logger.info("Created backup: " + zipFile.getFileName());

            if (safeReason.startsWith("auto") || safeReason.startsWith("pre_")) {
                pruneAutoBackups(Math.max(3, maxAutoBackupsToKeep));
            }
            return zipFile;
        } catch (IOException ex) {
            logger.error("Failed to create backup", ex);
            throw new StorageException("Failed to create backup: " + ex.getMessage(), ex);
        }
    }

    public synchronized void restoreBackup(Path zipFile) {
        if (zipFile == null || !Files.isRegularFile(zipFile)) {
            throw new StorageException("Selected backup file does not exist.");
        }

        Map<String, byte[]> entries = readAndValidateBackup(zipFile);

        // Always take a safety pre-restore backup before replacing live files
        createBackup("pre_restore", 20);

        for (String name : REQUIRED_DATA_FILES) {
            byte[] bytes = entries.get("data/" + name);
            if (bytes != null) {
                Path target = paths.getDataDir().resolve(name);
                // Write atomically through validated parsing
                Object parsed = switch (name) {
                    case "products.json" -> storage.parseBytes(bytes, ProductsData.class, name);
                    case "inventory.json" -> storage.parseBytes(bytes, InventoryData.class, name);
                    case "sales.json" -> storage.parseBytes(bytes, SalesData.class, name);
                    case "settings.json" -> storage.parseBytes(bytes, ShopSettings.class, name);
                    default -> null;
                };
                if (parsed != null) {
                    storage.writeAtomic(target, parsed);
                }
            }
        }

        // Restore individual bill JSON snapshots as well
        for (Map.Entry<String, byte[]> entry : entries.entrySet()) {
            String key = entry.getKey();
            if (key.startsWith("bills/") && key.toLowerCase().endsWith(".json")) {
                String fileName = key.substring("bills/".length());
                if (!fileName.contains("..") && !fileName.contains("/") && !fileName.contains("\\")) {
                    try {
                        Files.createDirectories(paths.getBillsDir());
                        Path dest = paths.getBillsDir().resolve(fileName);
                        Files.write(dest, entry.getValue());
                    } catch (IOException ex) {
                        logger.warn("Could not restore bill snapshot " + fileName + ": " + ex.getMessage());
                    }
                }
            }
        }

        logger.info("Restored backup: " + zipFile.getFileName());
    }

    public Map<String, byte[]> readAndValidateBackup(Path zipFile) {
        Map<String, byte[]> map = new HashMap<>();
        try (ZipInputStream zis = new ZipInputStream(Files.newInputStream(zipFile))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if (!entry.isDirectory()) {
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    byte[] buf = new byte[4096];
                    int read;
                    while ((read = zis.read(buf)) != -1) {
                        out.write(buf, 0, read);
                    }
                    map.put(entry.getName().replace('\\', '/'), out.toByteArray());
                }
                zis.closeEntry();
            }
        } catch (IOException ex) {
            throw new StorageException("Backup archive is unreadable or corrupted: " + ex.getMessage(), ex);
        }
        return validateMap(map, zipFile.getFileName().toString());
    }

    private Map<String, byte[]> validateMap(Map<String, byte[]> map, String name) {
        for (String req : REQUIRED_DATA_FILES) {
            String key = "data/" + req;
            if (!map.containsKey(key)) {
                throw new StorageException("Backup " + name + " is missing required file: " + key);
            }
        }
        storage.parseBytes(map.get("data/products.json"), ProductsData.class, "data/products.json");
        storage.parseBytes(map.get("data/inventory.json"), InventoryData.class, "data/inventory.json");
        storage.parseBytes(map.get("data/sales.json"), SalesData.class, "data/sales.json");
        storage.parseBytes(map.get("data/settings.json"), ShopSettings.class, "data/settings.json");
        return map;
    }

    public synchronized List<BackupInfo> listBackups() {
        List<BackupInfo> list = new ArrayList<>();
        if (!Files.isDirectory(paths.getBackupsDir())) {
            return list;
        }
        try (Stream<Path> stream = Files.list(paths.getBackupsDir())) {
            stream.filter(p -> p.getFileName().toString().toLowerCase().endsWith(".zip"))
                    .forEach(p -> {
                        try {
                            long size = Files.size(p);
                            LocalDateTime modified = LocalDateTime.ofInstant(
                                    Files.getLastModifiedTime(p).toInstant(),
                                    java.time.ZoneId.systemDefault());
                            String fn = p.getFileName().toString().toLowerCase();
                            String type = fn.contains("_manual_") ? "Manual"
                                    : fn.contains("_pre_restore_") ? "Pre-Restore"
                                    : fn.contains("_pre_") ? "Pre-Update"
                                    : "Automatic";
                            list.add(new BackupInfo(p, size, modified, type));
                        } catch (IOException ignored) {
                            // Skip unreadable entry
                        }
                    });
        } catch (IOException ex) {
            logger.warn("Could not list backups: " + ex.getMessage());
        }
        list.sort(Comparator.comparing(BackupInfo::getCreatedAt).reversed());
        return list;
    }

    private void pruneAutoBackups(int maxToKeep) {
        List<BackupInfo> autos = new ArrayList<>();
        for (BackupInfo b : listBackups()) {
            if (!"Manual".equals(b.getType())) {
                autos.add(b);
            }
        }
        for (int i = maxToKeep; i < autos.size(); i++) {
            try {
                Files.deleteIfExists(autos.get(i).getFile());
            } catch (IOException ignored) {
            }
        }
    }

    private static void addZipEntry(ZipOutputStream zos, String name, byte[] bytes) throws IOException {
        ZipEntry entry = new ZipEntry(name);
        zos.putNextEntry(entry);
        zos.write(bytes);
        zos.closeEntry();
    }
}
