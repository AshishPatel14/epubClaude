package com.ebookconverter;

import com.ebookconverter.model.Book;
import com.ebookconverter.model.BookMetadata;
import com.ebookconverter.model.Chapter;
import com.ebookconverter.model.enums.InputFormat;
import com.ebookconverter.model.enums.OutputFormat;
import com.ebookconverter.service.converter.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.*;

import static org.assertj.core.api.Assertions.*;

/**
 * Integration tests for the conversion pipeline.
 */
class ConversionPipelineTest {

    @TempDir
    Path tempDir;

    private Book buildSampleBook() {
        Book book = new Book(Path.of("test.epub"), InputFormat.EPUB3);
        BookMetadata meta = book.getMetadata();
        meta.setTitle("Sample Book");
        meta.addAuthor("John Doe");
        meta.setLanguage("en");
        meta.setPublisher("Test Publisher");
        meta.setIdentifier("urn:uuid:test-book-1234");
        meta.setDescription("A test book for unit testing.");

        Chapter ch1 = new Chapter("ch1", "Chapter One", "ch1.xhtml");
        ch1.addContentBlock(new Chapter.ContentBlock(Chapter.ContentBlock.BlockType.HEADING_1, "Introduction"));
        ch1.addContentBlock(new Chapter.ContentBlock(Chapter.ContentBlock.BlockType.PARAGRAPH,
                "This is the first paragraph of the book."));
        ch1.addContentBlock(new Chapter.ContentBlock(Chapter.ContentBlock.BlockType.PARAGRAPH,
                "This is the second paragraph with more content."));
        ch1.setPlainText("Introduction\nThis is the first paragraph.");
        book.addChapter(ch1);

        Chapter ch2 = new Chapter("ch2", "Chapter Two", "ch2.xhtml");
        ch2.addContentBlock(new Chapter.ContentBlock(Chapter.ContentBlock.BlockType.HEADING_1, "Main Content"));
        ch2.addContentBlock(new Chapter.ContentBlock(Chapter.ContentBlock.BlockType.PARAGRAPH,
                "Second chapter content."));

        java.util.List<String> items = java.util.List.of("Item One", "Item Two", "Item Three");
        Chapter.ContentBlock list = new Chapter.ContentBlock(Chapter.ContentBlock.BlockType.UNORDERED_LIST, "");
        list.setListItems(items);
        ch2.addContentBlock(list);
        book.addChapter(ch2);

        return book;
    }

    @Test
    void txtConverter_producesNonEmptyFile() throws Exception {
        Book book = buildSampleBook();
        Path output = tempDir.resolve("output.txt");
        new ToTxtConverter().convert(book, output);
        assertThat(output).exists();
        String content = Files.readString(output);
        assertThat(content).contains("Sample Book");
        assertThat(content).contains("John Doe");
        assertThat(content).contains("Introduction");
    }

    @Test
    void htmlConverter_producesValidHtml() throws Exception {
        Book book = buildSampleBook();
        Path output = tempDir.resolve("output.html");
        new ToHtmlConverter().convert(book, output);
        assertThat(output).exists();
        String content = Files.readString(output);
        assertThat(content).contains("<!DOCTYPE html>");
        assertThat(content).contains("Sample Book");
        assertThat(content).contains("<h2>Chapter One</h2>");
    }

    @Test
    void markdownConverter_producesFrontMatter() throws Exception {
        Book book = buildSampleBook();
        Path output = tempDir.resolve("output.md");
        new ToMarkdownConverter().convert(book, output);
        assertThat(output).exists();
        String content = Files.readString(output);
        assertThat(content).startsWith("---\n");
        assertThat(content).contains("title:");
        assertThat(content).contains("author:");
        assertThat(content).contains("## Chapter One");
    }

    @Test
    void epub3Converter_producesValidZip() throws Exception {
        Book book = buildSampleBook();
        Path output = tempDir.resolve("output.epub");
        new ToEpub3Converter().convert(book, output);
        assertThat(output).exists();
        assertThat(Files.size(output)).isGreaterThan(1000L);

        // Verify it's a valid ZIP with required entries
        try (java.util.zip.ZipFile zip = new java.util.zip.ZipFile(output.toFile())) {
            assertThat(zip.getEntry("mimetype")).isNotNull();
            assertThat(zip.getEntry("META-INF/container.xml")).isNotNull();
            assertThat(zip.getEntry("OEBPS/content.opf")).isNotNull();
            assertThat(zip.getEntry("OEBPS/nav.xhtml")).isNotNull();
        }
    }

    @Test
    void pdfConverter_producesNonEmptyPdf() throws Exception {
        Book book = buildSampleBook();
        Path output = tempDir.resolve("output.pdf");
        new ToPdfConverter().convert(book, output);
        assertThat(output).exists();
        assertThat(Files.size(output)).isGreaterThan(500L);
        // Verify PDF magic bytes
        byte[] magic = new byte[5];
        try (var is = Files.newInputStream(output)) {
            is.read(magic);
        }
        assertThat(new String(magic)).startsWith("%PDF");
    }

    @Test
    void converterFactory_findsAllConverters() {
        ConverterFactory factory = new ConverterFactory();
        assertThat(factory.getConverter(OutputFormat.PDF)).isPresent();
        assertThat(factory.getConverter(OutputFormat.EPUB3)).isPresent();
        assertThat(factory.getConverter(OutputFormat.DOCX)).isPresent();
        assertThat(factory.getConverter(OutputFormat.HTML)).isPresent();
        assertThat(factory.getConverter(OutputFormat.TXT)).isPresent();
        assertThat(factory.getConverter(OutputFormat.MARKDOWN)).isPresent();
    }
}
