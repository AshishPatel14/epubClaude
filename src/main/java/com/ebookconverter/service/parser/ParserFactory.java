package com.ebookconverter.service.parser;

import com.ebookconverter.model.enums.InputFormat;
import com.ebookconverter.service.recovery.EpubRecoveryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.*;

/**
 * Factory that selects the appropriate {@link ParserStrategy} for a given file.
 *
 * <p>Parsers are registered in priority order. The factory first tries to match
 * by file inspection (canParse), then falls back to extension.</p>
 */
public class ParserFactory {

    private static final Logger log = LoggerFactory.getLogger(ParserFactory.class);

    private final List<ParserStrategy> parsers;

    public ParserFactory(EpubRecoveryService recoveryService) {
        parsers = new ArrayList<>();
        // Register parsers — EPUB first as it shares .zip extension
        parsers.add(new EpubParser(recoveryService));
        parsers.add(new PdfParser());
        parsers.add(new DocxParser());
        parsers.add(new HtmlParser());
        parsers.add(new TxtParser());
        parsers.add(new MarkdownParser());
    }

    /**
     * Register an additional parser (plugin model).
     */
    public void registerParser(ParserStrategy parser) {
        parsers.add(0, parser); // higher priority
        log.info("Registered parser: {}", parser.getParserName());
    }

    /**
     * Returns the best parser for the given file, or empty if none found.
     */
    public Optional<ParserStrategy> getParser(Path filePath) {
        // First pass: canParse() inspection
        for (ParserStrategy parser : parsers) {
            try {
                if (parser.canParse(filePath)) {
                    log.debug("Selected parser {} for {}", parser.getParserName(), filePath.getFileName());
                    return Optional.of(parser);
                }
            } catch (Exception e) {
                log.warn("Parser {} threw during canParse: {}", parser.getParserName(), e.getMessage());
            }
        }

        // Second pass: extension-based match
        String ext = filePath.getFileName().toString();
        int dot = ext.lastIndexOf('.');
        if (dot >= 0) {
            InputFormat format = InputFormat.fromExtension(ext.substring(dot + 1));
            for (ParserStrategy parser : parsers) {
                if (parser.getSupportedFormats().contains(format)) {
                    log.debug("Extension-matched parser {} for {}", parser.getParserName(), filePath.getFileName());
                    return Optional.of(parser);
                }
            }
        }

        log.warn("No parser found for: {}", filePath.getFileName());
        return Optional.empty();
    }

    public List<ParserStrategy> getAllParsers() {
        return Collections.unmodifiableList(parsers);
    }
}
