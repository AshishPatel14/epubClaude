package com.ebookconverter.service.validation;

import com.ebookconverter.model.*;
import com.ebookconverter.model.enums.EPUBVersion;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * Internal EPUB structural validation.
 * Checks metadata completeness, spine integrity, image alt text, and more.
 */
public class EpubValidationService implements ValidationStrategy {

    private static final Logger log = LoggerFactory.getLogger(EpubValidationService.class);

    @Override
    public String getValidatorName() {
        return "EPUB Structural Validator";
    }

    @Override
    public List<ValidationIssue> validate(Book book) {
        List<ValidationIssue> issues = new ArrayList<>();
        log.info("Validating EPUB structure for: {}", book.getMetadata().getTitle());

        validateMetadata(book, issues);
        validateSpine(book, issues);
        validateImages(book, issues);
        validateTOC(book, issues);
        validateCss(book, issues);
        validateChapters(book, issues);

        book.setValidated(true);
        book.getValidationIssues().addAll(issues);
        log.info("Validation complete: {} issues found", issues.size());
        return issues;
    }

    private void validateMetadata(Book book, List<ValidationIssue> issues) {
        BookMetadata meta = book.getMetadata();

        if (meta.getTitle() == null || meta.getTitle().isBlank()) {
            issues.add(ValidationIssue.error(
                    ValidationIssue.Category.METADATA,
                    "META-001", "Missing or empty dc:title", "OPF metadata"));
        }

        if (meta.getLanguage() == null || meta.getLanguage().isBlank()) {
            issues.add(ValidationIssue.warning(
                    ValidationIssue.Category.METADATA,
                    "META-002", "Missing dc:language", "OPF metadata"));
        } else if (!isValidLanguageTag(meta.getLanguage())) {
            issues.add(ValidationIssue.warning(
                    ValidationIssue.Category.METADATA,
                    "META-003", "Invalid language tag: " + meta.getLanguage(), "OPF metadata"));
        }

        if (meta.getIdentifier() == null || meta.getIdentifier().isBlank()) {
            issues.add(ValidationIssue.warning(
                    ValidationIssue.Category.METADATA,
                    "META-004", "Missing dc:identifier (ISBN/UUID)", "OPF metadata"));
        }

        if (meta.getAuthors().isEmpty()) {
            issues.add(ValidationIssue.warning(
                    ValidationIssue.Category.METADATA,
                    "META-005", "Missing dc:creator (author)", "OPF metadata"));
        }

        if (meta.getEpubVersion() == null || meta.getEpubVersion() == EPUBVersion.UNKNOWN) {
            issues.add(ValidationIssue.warning(
                    ValidationIssue.Category.METADATA,
                    "META-006", "EPUB version could not be determined", "OPF package"));
        }
    }

    private void validateSpine(Book book, List<ValidationIssue> issues) {
        if (book.getSpine().isEmpty() && book.getChapters().isEmpty()) {
            issues.add(ValidationIssue.error(
                    ValidationIssue.Category.SPINE,
                    "SPINE-001", "EPUB spine is empty — no readable content", "OPF spine"));
        }

        for (String spineItem : book.getSpine()) {
            boolean found = book.getChapters().stream()
                    .anyMatch(c -> spineItem.equals(c.getHref()));
            if (!found) {
                issues.add(ValidationIssue.warning(
                        ValidationIssue.Category.SPINE,
                        "SPINE-002", "Spine item not found in parsed chapters: " + spineItem,
                        spineItem));
            }
        }
    }

    private void validateImages(Book book, List<ValidationIssue> issues) {
        for (BookImage image : book.getImages().values()) {
            if (image.getAltText() == null || image.getAltText().isBlank()) {
                image.setHasMissingAltText(true);
                issues.add(ValidationIssue.warning(
                        ValidationIssue.Category.ACCESSIBILITY,
                        "ACC-001", "Image missing alt text: " + image.getHref(),
                        image.getHref()));
            }

            if (image.getMimeType() == null || image.getMimeType().isBlank()) {
                issues.add(ValidationIssue.warning(
                        ValidationIssue.Category.IMAGE,
                        "IMG-001", "Image missing media-type: " + image.getHref(),
                        image.getHref()));
            }
        }
    }

    private void validateTOC(Book book, List<ValidationIssue> issues) {
        if (book.getTableOfContents().isEmpty()) {
            issues.add(ValidationIssue.warning(
                    ValidationIssue.Category.TOC,
                    "TOC-001", "Table of contents is empty or missing", "NCX/nav"));
        }
    }

    private void validateCss(Book book, List<ValidationIssue> issues) {
        for (java.util.Map.Entry<String, String> css : book.getCssFiles().entrySet()) {
            if (css.getValue() == null || css.getValue().isBlank()) {
                issues.add(ValidationIssue.info(
                        ValidationIssue.Category.CSS,
                        "CSS-001", "Empty CSS file: " + css.getKey(),
                        css.getKey()));
            }
        }
    }

    private void validateChapters(Book book, List<ValidationIssue> issues) {
        for (Chapter chapter : book.getChapters()) {
            if (chapter.getPlainText() == null || chapter.getPlainText().isBlank()) {
                if (!chapter.isNavigationDocument()) {
                    issues.add(ValidationIssue.info(
                            ValidationIssue.Category.STRUCTURE,
                            "CHAP-001", "Chapter appears empty: " + chapter.getTitle(),
                            chapter.getHref()));
                }
            }
        }
    }

    private boolean isValidLanguageTag(String lang) {
        return lang.matches("[a-z]{2,3}(-[A-Z]{2,3})?(-[a-zA-Z0-9]+)*");
    }
}
