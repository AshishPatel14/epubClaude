package com.ebookconverter;

import com.ebookconverter.model.*;
import com.ebookconverter.model.enums.InputFormat;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.*;

/**
 * Unit tests for the Book model and related domain objects.
 */
class BookModelTest {

    @Test
    void book_chapterCount_incrementsOnAdd() {
        Book book = new Book();
        assertThat(book.getChapterCount()).isEqualTo(0);
        book.addChapter(new Chapter("c1", "Ch 1", "c1.xhtml"));
        book.addChapter(new Chapter("c2", "Ch 2", "c2.xhtml"));
        assertThat(book.getChapterCount()).isEqualTo(2);
    }

    @Test
    void book_wordCount_countsByChapterText() {
        Book book = new Book();
        Chapter ch = new Chapter("c1", "Ch 1", "c1.xhtml");
        ch.setPlainText("Hello World this is a test");
        book.addChapter(ch);
        assertThat(book.getTotalWordCount()).isEqualTo(6);
    }

    @Test
    void bookMetadata_displayTitle_returnsTitle() {
        BookMetadata meta = new BookMetadata("My Book");
        assertThat(meta.getDisplayTitle()).isEqualTo("My Book");
    }

    @Test
    void bookMetadata_displayTitle_returnsUnknownWhenNull() {
        BookMetadata meta = new BookMetadata();
        assertThat(meta.getDisplayTitle()).isEqualTo("Untitled");
    }

    @Test
    void bookMetadata_displayAuthors_returnsAllAuthors() {
        BookMetadata meta = new BookMetadata();
        meta.addAuthor("Alice");
        meta.addAuthor("Bob");
        assertThat(meta.getDisplayAuthors()).isEqualTo("Alice; Bob");
    }

    @Test
    void book_hasErrors_trueWhenFatalIssuePresent() {
        Book book = new Book();
        book.addValidationIssue(ValidationIssue.fatal(
                ValidationIssue.Category.STRUCTURE, "S001", "Fatal error", "test.xhtml"));
        assertThat(book.hasErrors()).isTrue();
    }

    @Test
    void book_hasErrors_falseWhenOnlyWarnings() {
        Book book = new Book();
        book.addValidationIssue(ValidationIssue.warning(
                ValidationIssue.Category.METADATA, "M001", "Warning", "test.opf"));
        assertThat(book.hasErrors()).isFalse();
    }

    @Test
    void tocEntry_childDepthIncrements() {
        TOCEntry parent = new TOCEntry("Part 1", "part1.xhtml");
        parent.setDepth(0);
        TOCEntry child = new TOCEntry("Chapter 1", "ch1.xhtml");
        parent.addChild(child);
        assertThat(child.getDepth()).isEqualTo(1);
        assertThat(child.getParent()).isSameAs(parent);
    }

    @Test
    void conversionJob_canRetry_falseWhenMaxRetriesReached() {
        com.ebookconverter.model.ConversionJob job = new com.ebookconverter.model.ConversionJob();
        job.setStatus(com.ebookconverter.model.enums.ConversionStatus.FAILED);
        job.setMaxRetries(3);
        job.setRetryCount(3);
        assertThat(job.canRetry()).isFalse();
    }

    @Test
    void conversionJob_canRetry_trueWhenBelowMax() {
        com.ebookconverter.model.ConversionJob job = new com.ebookconverter.model.ConversionJob();
        job.setStatus(com.ebookconverter.model.enums.ConversionStatus.FAILED);
        job.setMaxRetries(3);
        job.setRetryCount(1);
        assertThat(job.canRetry()).isTrue();
    }
}
