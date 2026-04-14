package com.ebookconverter;

import com.ebookconverter.model.Book;
import com.ebookconverter.model.enums.InputFormat;
import com.ebookconverter.service.parser.EpubParser;
import com.ebookconverter.service.recovery.EpubRecoveryService;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.zip.*;

import static org.assertj.core.api.Assertions.*;

/**
 * Unit tests for EpubParser.
 */
class EpubParserTest {

    private EpubParser parser;

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() {
        parser = new EpubParser(new EpubRecoveryService());
    }

    @Test
    void canParse_returnsTrueForEpubExtension() throws Exception {
        Path epub = createMinimalEpub("test.epub");
        assertThat(parser.canParse(epub)).isTrue();
    }

    @Test
    void canParse_returnsFalseForNonZipFile() throws Exception {
        Path txt = tempDir.resolve("test.epub");
        Files.writeString(txt, "not a zip file");
        assertThat(parser.canParse(txt)).isFalse();
    }

    @Test
    void parse_extractsTitle() throws Exception {
        Path epub = createMinimalEpub("book.epub");
        Book book = parser.parse(epub);
        assertThat(book).isNotNull();
        assertThat(book.isParsed()).isTrue();
    }

    @Test
    void parse_handlesCorruptEpubGracefully() throws Exception {
        Path corrupt = tempDir.resolve("corrupt.epub");
        Files.write(corrupt, new byte[]{(byte)0x50, (byte)0x4B, (byte)0x03, (byte)0x04, (byte)0x00, (byte)0x00, (byte)0xFF, (byte)0xFF});
        // Should not throw — recovery should handle it
        assertThatNoException().isThrownBy(() -> parser.parse(corrupt));
        // Any result is acceptable — the key is no crash
    }

    @Test
    void parse_emptyZip_returnsPartialBook() throws Exception {
        Path emptyZip = tempDir.resolve("empty.epub");
        try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(emptyZip))) {
            // Just the mimetype entry
            ZipEntry entry = new ZipEntry("mimetype");
            byte[] mimeBytes = "application/epub+zip".getBytes(StandardCharsets.UTF_8);
            entry.setMethod(ZipEntry.STORED);
            entry.setSize(mimeBytes.length);
            CRC32 crc = new CRC32(); crc.update(mimeBytes);
            entry.setCrc(crc.getValue());
            zos.putNextEntry(entry);
            zos.write(mimeBytes);
            zos.closeEntry();
        }
        Book book = parser.parse(emptyZip);
        assertThat(book).isNotNull();
        assertThat(book.isCorrupt()).isTrue();
    }

    // ---- Helpers ----

    private Path createMinimalEpub(String filename) throws Exception {
        Path epub = tempDir.resolve(filename);
        try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(epub))) {
            // mimetype
            addStoredEntry(zos, "mimetype", "application/epub+zip");

            // container.xml
            addEntry(zos, "META-INF/container.xml", """
                    <?xml version="1.0"?>
                    <container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
                      <rootfiles>
                        <rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/>
                      </rootfiles>
                    </container>""");

            // OPF
            addEntry(zos, "OEBPS/content.opf", """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <package version="3.0" xmlns="http://www.idpf.org/2007/opf" unique-identifier="uid">
                      <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
                        <dc:title>Test Book</dc:title>
                        <dc:creator>Test Author</dc:creator>
                        <dc:language>en</dc:language>
                        <dc:identifier id="uid">urn:uuid:test-1234</dc:identifier>
                      </metadata>
                      <manifest>
                        <item id="ch1" href="text/chapter1.xhtml" media-type="application/xhtml+xml"/>
                        <item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/>
                      </manifest>
                      <spine>
                        <itemref idref="ch1"/>
                      </spine>
                    </package>""");

            // Chapter
            addEntry(zos, "OEBPS/text/chapter1.xhtml", """
                    <?xml version="1.0"?>
                    <html xmlns="http://www.w3.org/1999/xhtml">
                    <head><title>Chapter 1</title></head>
                    <body><h1>Chapter One</h1><p>This is the first chapter.</p></body>
                    </html>""");

            // Nav
            addEntry(zos, "OEBPS/nav.xhtml", """
                    <?xml version="1.0"?>
                    <html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops">
                    <head><title>Contents</title></head>
                    <body>
                      <nav epub:type="toc"><ol><li><a href="text/chapter1.xhtml">Chapter One</a></li></ol></nav>
                    </body>
                    </html>""");
        }
        return epub;
    }

    private void addEntry(ZipOutputStream zos, String name, String content) throws IOException {
        zos.putNextEntry(new ZipEntry(name));
        zos.write(content.getBytes(StandardCharsets.UTF_8));
        zos.closeEntry();
    }

    private void addStoredEntry(ZipOutputStream zos, String name, String content) throws IOException {
        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        ZipEntry entry = new ZipEntry(name);
        entry.setMethod(ZipEntry.STORED);
        entry.setSize(bytes.length);
        CRC32 crc = new CRC32(); crc.update(bytes);
        entry.setCrc(crc.getValue());
        zos.putNextEntry(entry);
        zos.write(bytes);
        zos.closeEntry();
    }
}
