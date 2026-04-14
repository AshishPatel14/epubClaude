package com.ebookconverter.service.converter;

import com.ebookconverter.exception.ConversionException;
import com.ebookconverter.model.Book;
import com.ebookconverter.model.enums.OutputFormat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

/**
 * Converts a Book model to plain text.
 */
public class ToTxtConverter extends AbstractConverter {

    @Override
    public Set<OutputFormat> getSupportedOutputFormats() {
        return Set.of(OutputFormat.TXT);
    }

    @Override
    public void convert(Book book, Path outputPath) {
        log.info("Converting to TXT: {}", outputPath);
        ensureOutputDirectory(outputPath);
        try {
            String text = buildPlainText(book);
            Files.writeString(outputPath, text, StandardCharsets.UTF_8);
            log.info("TXT written to: {}", outputPath);
        } catch (IOException e) {
            throw new ConversionException("TXT conversion failed: " + e.getMessage(), e);
        }
    }
}
