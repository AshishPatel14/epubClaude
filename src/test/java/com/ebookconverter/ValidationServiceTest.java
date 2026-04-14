package com.ebookconverter;

import com.ebookconverter.model.*;
import com.ebookconverter.model.enums.EPUBVersion;
import com.ebookconverter.model.enums.InputFormat;
import com.ebookconverter.service.validation.EpubValidationService;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

/**
 * Unit tests for EpubValidationService.
 */
class ValidationServiceTest {

    private final EpubValidationService validator = new EpubValidationService();

    @Test
    void validate_emptyBook_reportsErrors() {
        Book book = new Book(Path.of("empty.epub"), InputFormat.EPUB3);
        List<ValidationIssue> issues = validator.validate(book);
        assertThat(issues).isNotEmpty();
        boolean hasMetaError = issues.stream()
                .anyMatch(i -> i.getCode().equals("META-001"));
        assertThat(hasMetaError).isTrue();
    }

    @Test
    void validate_bookWithTitle_noTitleError() {
        Book book = new Book(Path.of("book.epub"), InputFormat.EPUB3);
        book.getMetadata().setTitle("My Book");
        book.getMetadata().setLanguage("en");
        book.getMetadata().setEpubVersion(EPUBVersion.EPUB3);

        // Add a chapter so spine check passes
        Chapter ch = new Chapter("c1", "Chapter 1", "c1.xhtml");
        ch.setPlainText("Content");
        book.addChapter(ch);

        List<ValidationIssue> issues = validator.validate(book);
        boolean hasTitleError = issues.stream()
                .anyMatch(i -> i.getCode().equals("META-001"));
        assertThat(hasTitleError).isFalse();
    }

    @Test
    void validate_imageMissingAltText_reportsAccessibilityWarning() {
        Book book = new Book(Path.of("book.epub"), InputFormat.EPUB3);
        book.getMetadata().setTitle("Book");
        book.getMetadata().setLanguage("en");

        BookImage image = new BookImage("img1", "images/cover.jpg", "image/jpeg");
        // No alt text set
        book.addImage(image);

        List<ValidationIssue> issues = validator.validate(book);
        boolean hasAltTextWarning = issues.stream()
                .anyMatch(i -> i.getCode().equals("ACC-001"));
        assertThat(hasAltTextWarning).isTrue();
    }

    @Test
    void validate_neverThrows() {
        // Validation must be fault-tolerant — never crash even on null-heavy books
        Book emptyBook = new Book();
        assertThatNoException().isThrownBy(() -> validator.validate(emptyBook));
    }
}
