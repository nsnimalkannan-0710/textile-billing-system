package com.textilebilling.storage;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Simple thread-safe file logger storing operational messages and errors in logs/app.log.
 */
public class AppLogger {
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final Path logFile;

    public AppLogger(Path logFile) {
        this.logFile = logFile;
    }

    public synchronized void info(String message) {
        write("INFO", message, null);
    }

    public synchronized void warn(String message) {
        write("WARN", message, null);
    }

    public synchronized void error(String message, Throwable throwable) {
        write("ERROR", message, throwable);
    }

    private void write(String level, String message, Throwable throwable) {
        StringBuilder sb = new StringBuilder();
        sb.append(TS.format(LocalDateTime.now()))
                .append(" [").append(level).append("] ")
                .append(message)
                .append(System.lineSeparator());
        if (throwable != null) {
            StringWriter sw = new StringWriter();
            throwable.printStackTrace(new PrintWriter(sw));
            sb.append(sw).append(System.lineSeparator());
        }
        try {
            if (logFile.getParent() != null) {
                Files.createDirectories(logFile.getParent());
            }
            Files.writeString(logFile, sb.toString(), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ignored) {
            // Never crash the shop UI because logging failed
        }
    }
}
