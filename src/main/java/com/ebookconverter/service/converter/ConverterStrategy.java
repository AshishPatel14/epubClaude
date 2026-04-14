package com.ebookconverter.service.converter;

import com.ebookconverter.model.Book;
import com.ebookconverter.model.enums.OutputFormat;

import java.nio.file.Path;
import java.util.Set;

/**
 * Strategy interface for all document converters.
 * Each implementation converts a normalized {@link Book} to a specific output format.
 */
public interface ConverterStrategy {

    /**
     * Returns the set of output formats this converter can produce.
     */
    Set<OutputFormat> getSupportedOutputFormats();

    /**
     * Convert the given book model and write the result to outputPath.
     *
     * @param book       normalized book model (already parsed)
     * @param outputPath target file or directory path
     * @throws com.ebookconverter.exception.ConversionException on failure
     */
    void convert(Book book, Path outputPath);

    /**
     * Returns a human-readable name for this converter.
     */
    default String getConverterName() {
        return getClass().getSimpleName();
    }
}
