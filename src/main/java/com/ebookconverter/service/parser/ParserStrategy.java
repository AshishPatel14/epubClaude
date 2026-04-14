package com.ebookconverter.service.parser;

import com.ebookconverter.model.Book;
import com.ebookconverter.model.enums.InputFormat;

import java.nio.file.Path;
import java.util.Set;

/**
 * Strategy interface for all document parsers.
 * Each parser implementation handles one or more input formats
 * and produces a normalized {@link Book} model.
 */
public interface ParserStrategy {

    /**
     * Returns the set of input formats this parser can handle.
     */
    Set<InputFormat> getSupportedFormats();

    /**
     * Returns true if this parser can handle the given file.
     * Implementations should inspect MIME type and file headers,
     * not just the extension.
     */
    boolean canParse(Path filePath);

    /**
     * Parse the given file and return a normalized Book model.
     * Must never throw for recoverable errors — instead set
     * {@code book.setCorrupt(true)} and populate repair hints.
     *
     * @param filePath path to the source file
     * @return populated Book (may be partial if file is corrupt)
     * @throws com.ebookconverter.exception.ParserException for truly unrecoverable failures
     */
    Book parse(Path filePath);

    /**
     * Returns a human-readable name for this parser.
     */
    default String getParserName() {
        return getClass().getSimpleName();
    }
}
