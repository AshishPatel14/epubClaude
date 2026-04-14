package com.ebookconverter.service.parser;

import com.ebookconverter.model.Book;
import com.ebookconverter.model.BookMetadata;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Base class providing common utility methods for all parser implementations.
 */
public abstract class AbstractParser implements ParserStrategy {

    protected final Logger log = LoggerFactory.getLogger(getClass());

    /**
     * Detect MIME type of file using Apache Tika.
     */
    protected String detectMimeType(Path filePath) {
        try {
            org.apache.tika.Tika tika = new org.apache.tika.Tika();
            return tika.detect(filePath.toFile());
        } catch (IOException e) {
            log.warn("Could not detect MIME type for {}: {}", filePath, e.getMessage());
            return "application/octet-stream";
        }
    }

    /**
     * Read first N bytes of file for magic byte detection.
     */
    protected byte[] readMagicBytes(Path filePath, int count) {
        try {
            byte[] buf = new byte[count];
            try (var is = Files.newInputStream(filePath)) {
                int read = is.read(buf);
                if (read < count) {
                    byte[] result = new byte[read];
                    System.arraycopy(buf, 0, result, 0, read);
                    return result;
                }
            }
            return buf;
        } catch (IOException e) {
            log.warn("Could not read magic bytes from {}: {}", filePath, e.getMessage());
            return new byte[0];
        }
    }

    /**
     * Check if file starts with ZIP magic bytes (PK\x03\x04).
     */
    protected boolean isZipFile(Path filePath) {
        byte[] magic = readMagicBytes(filePath, 4);
        return magic.length >= 4
                && magic[0] == 0x50 && magic[1] == 0x4B
                && magic[2] == 0x03 && magic[3] == 0x04;
    }

    /**
     * Check if file starts with PDF magic bytes (%PDF).
     */
    protected boolean isPdfFile(Path filePath) {
        byte[] magic = readMagicBytes(filePath, 5);
        return magic.length >= 4
                && magic[0] == 0x25 && magic[1] == 0x50
                && magic[2] == 0x44 && magic[3] == 0x46;
    }

    /**
     * Extract file extension (lowercase, without dot).
     */
    protected String getExtension(Path filePath) {
        String name = filePath.getFileName().toString();
        int idx = name.lastIndexOf('.');
        if (idx < 0 || idx == name.length() - 1) return "";
        return name.substring(idx + 1).toLowerCase();
    }

    /**
     * Create a minimal Book shell with source info populated.
     */
    protected Book createBookShell(Path filePath) {
        Book book = new Book();
        book.setSourceFile(filePath);
        try {
            book.getMetadata().setFileSizeBytes(Files.size(filePath));
        } catch (IOException ignored) {}
        return book;
    }

    /**
     * Safely trim a string that may be null.
     */
    protected String safe(String s) {
        return s == null ? "" : s.trim();
    }

    /**
     * Set a minimal metadata fallback when extraction fails.
     */
    protected void applyFallbackMetadata(Book book, Path filePath) {
        BookMetadata meta = book.getMetadata();
        if (meta.getTitle() == null || meta.getTitle().isBlank()) {
            String name = filePath.getFileName().toString();
            int dot = name.lastIndexOf('.');
            meta.setTitle(dot > 0 ? name.substring(0, dot) : name);
        }
        if (meta.getLanguage() == null) {
            meta.setLanguage("en");
        }
    }
}
