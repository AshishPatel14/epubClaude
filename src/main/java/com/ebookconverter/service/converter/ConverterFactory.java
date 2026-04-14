package com.ebookconverter.service.converter;

import com.ebookconverter.model.enums.OutputFormat;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

/**
 * Factory that selects the appropriate {@link ConverterStrategy} for an output format.
 */
public class ConverterFactory {

    private static final Logger log = LoggerFactory.getLogger(ConverterFactory.class);

    private final List<ConverterStrategy> converters;
    private final Map<OutputFormat, ConverterStrategy> formatIndex = new EnumMap<>(OutputFormat.class);

    public ConverterFactory() {
        converters = new ArrayList<>();
        register(new ToPdfConverter());
        register(new ToEpub3Converter());
        register(new ToDocxConverter());
        register(new ToHtmlConverter());
        register(new ToTxtConverter());
        register(new ToMarkdownConverter());
    }

    public void register(ConverterStrategy converter) {
        converters.add(converter);
        for (OutputFormat format : converter.getSupportedOutputFormats()) {
            formatIndex.put(format, converter);
        }
        log.debug("Registered converter: {} for {}", converter.getConverterName(),
                converter.getSupportedOutputFormats());
    }

    public Optional<ConverterStrategy> getConverter(OutputFormat format) {
        ConverterStrategy converter = formatIndex.get(format);
        if (converter == null) {
            log.warn("No converter registered for output format: {}", format);
            return Optional.empty();
        }
        return Optional.of(converter);
    }

    public List<OutputFormat> getSupportedFormats() {
        return new ArrayList<>(formatIndex.keySet());
    }
}
