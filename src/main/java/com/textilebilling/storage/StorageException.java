package com.textilebilling.storage;

/**
 * Thrown when reading, validating, or writing local application data fails.
 */
public class StorageException extends RuntimeException {
    public StorageException(String message) {
        super(message);
    }

    public StorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
