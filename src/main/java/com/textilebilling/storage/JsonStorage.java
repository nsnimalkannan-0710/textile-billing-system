package com.textilebilling.storage;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.function.Supplier;

/**
 * Atomic JSON file persistence using Jackson.
 * Writes data to a temp file, forces bytes to disk, then replaces the target file atomically.
 */
public class JsonStorage {
    private final ObjectMapper mapper;
    private final AppLogger logger;

    public JsonStorage(AppLogger logger) {
        this.logger = logger;
        this.mapper = new ObjectMapper();
        this.mapper.registerModule(new JavaTimeModule());
        this.mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        this.mapper.enable(SerializationFeature.INDENT_OUTPUT);
        this.mapper.disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    }

    public ObjectMapper getMapper() {
        return mapper;
    }

    public synchronized <T> T readOrCreate(Path file, Class<T> type, Supplier<T> defaultSupplier) {
        if (!Files.exists(file)) {
            T initial = defaultSupplier.get();
            writeAtomic(file, initial);
            return initial;
        }
        return readStrict(file, type);
    }

    public synchronized <T> T readStrict(Path file, Class<T> type) {
        if (!Files.exists(file)) {
            throw new StorageException("Required data file is missing: " + file.toAbsolutePath());
        }
        try {
            byte[] bytes = Files.readAllBytes(file);
            if (bytes.length == 0) {
                throw new StorageException("Data file is empty or corrupted: " + file.getFileName()
                        + ". Restore from a valid backup before making changes.");
            }
            T parsed = mapper.readValue(bytes, type);
            if (parsed == null) {
                throw new StorageException("Data file parsed to empty content: " + file.getFileName());
            }
            return parsed;
        } catch (StorageException ex) {
            if (logger != null) {
                logger.error("Storage error reading " + file, ex);
            }
            throw ex;
        } catch (IOException ex) {
            if (logger != null) {
                logger.error("Failed to parse JSON file " + file, ex);
            }
            throw new StorageException("Data file is unreadable or invalid JSON: " + file.getFileName()
                    + " (" + ex.getMessage() + "). The original file has been left untouched.", ex);
        }
    }

    public synchronized <T> T parseBytes(byte[] bytes, Class<T> type, String label) {
        try {
            T parsed = mapper.readValue(bytes, type);
            if (parsed == null) {
                throw new StorageException("Backup entry is empty: " + label);
            }
            return parsed;
        } catch (IOException ex) {
            throw new StorageException("Invalid JSON in " + label + ": " + ex.getMessage(), ex);
        }
    }

    public synchronized void writeAtomic(Path target, Object value) {
        if (value == null) {
            throw new StorageException("Refusing to write null data to " + target.getFileName());
        }
        try {
            if (target.getParent() != null) {
                Files.createDirectories(target.getParent());
            }
            // Serialize and validate in memory first so we never create partial output on failure
            byte[] jsonBytes = mapper.writeValueAsBytes(value);
            mapper.readTree(jsonBytes);

            Path tempFile = target.resolveSibling(target.getFileName().toString() + ".tmp");
            try (FileChannel channel = FileChannel.open(tempFile,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.TRUNCATE_EXISTING,
                    StandardOpenOption.WRITE)) {
                ByteBuffer buf = ByteBuffer.wrap(jsonBytes);
                while (buf.hasRemaining()) {
                    channel.write(buf);
                }
                channel.force(true);
            }

            try {
                Files.move(tempFile, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(tempFile, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            if (logger != null) {
                logger.error("Failed atomic write to " + target, ex);
            }
            throw new StorageException("Failed to save " + target.getFileName() + ": " + ex.getMessage(), ex);
        }
    }

    public synchronized String toPrettyJson(Object value) {
        try {
            return new String(mapper.writeValueAsBytes(value), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new StorageException("Failed to serialize JSON: " + ex.getMessage(), ex);
        }
    }
}
