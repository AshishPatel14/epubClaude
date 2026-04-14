package com.ebookconverter.service.parser;

import com.ebookconverter.model.*;
import com.ebookconverter.model.enums.InputFormat;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Parser for HTML, XHTML, and XML files using JSoup.
 */
public class HtmlParser extends AbstractParser {

    private static final Logger log = LoggerFactory.getLogger(HtmlParser.class);

    @Override
    public Set<InputFormat> getSupportedFormats() {
        return Set.of(InputFormat.HTML, InputFormat.XHTML, InputFormat.XML);
    }

    @Override
    public boolean canParse(Path filePath) {
        String ext = getExtension(filePath);
        return ext.equals("html") || ext.equals("htm")
                || ext.equals("xhtml") || ext.equals("xml");
    }

    @Override
    public Book parse(Path filePath) {
        log.info("Parsing HTML/XHTML: {}", filePath);
        Book book = createBookShell(filePath);
        book.setSourceFormat(InputFormat.HTML);

        try {
            String content = Files.readString(filePath, StandardCharsets.UTF_8);
            Document doc = Jsoup.parse(content);

            BookMetadata meta = book.getMetadata();

            // Extract from <head>
            meta.setTitle(doc.title());
            Element metaAuthor = doc.selectFirst("meta[name=author]");
            if (metaAuthor != null) meta.addAuthor(metaAuthor.attr("content"));
            Element metaDesc = doc.selectFirst("meta[name=description]");
            if (metaDesc != null) meta.setDescription(metaDesc.attr("content"));
            Element metaLang = doc.selectFirst("html[lang]");
            if (metaLang != null) meta.setLanguage(metaLang.attr("lang"));

            // Extract OG metadata
            Element ogTitle = doc.selectFirst("meta[property=og:title]");
            if (ogTitle != null && meta.getTitle().isBlank()) {
                meta.setTitle(ogTitle.attr("content"));
            }

            // Build content blocks from body
            Chapter chapter = new Chapter("content", meta.getTitle(), filePath.toString());
            StringBuilder plainText = new StringBuilder();

            if (doc.body() != null) {
                for (Element el : doc.body().children()) {
                    processElement(el, chapter, plainText);
                }
            }
            chapter.setPlainText(plainText.toString());
            book.addChapter(chapter);

            // Extract inline images referenced in HTML
            doc.select("img[src]").forEach(img -> {
                String src = img.attr("src");
                if (!src.startsWith("http") && !src.startsWith("data:")) {
                    BookImage image = new BookImage(src, src, "image/*");
                    image.setAltText(img.attr("alt"));
                    book.addImage(image);
                }
            });

            // Extract CSS links
            doc.select("link[rel=stylesheet]").forEach(link -> {
                String href = link.attr("href");
                if (!href.isEmpty()) book.addCssFile(href, "");
            });

            // Extract inline styles
            doc.select("style").forEach(style -> {
                if (!style.html().isBlank()) {
                    book.addCssFile("inline-style.css", style.html());
                }
            });

        } catch (IOException e) {
            log.error("Failed to parse HTML {}: {}", filePath, e.getMessage());
            book.setCorrupt(true);
            book.addWarning("HTML parse error: " + e.getMessage());
        }

        applyFallbackMetadata(book, filePath);
        book.setParsed(true);
        return book;
    }

    private void processElement(Element el, Chapter chapter, StringBuilder plainText) {
        String tag = el.tagName().toLowerCase();
        Chapter.ContentBlock block = switch (tag) {
            case "h1" -> new Chapter.ContentBlock(Chapter.ContentBlock.BlockType.HEADING_1, el.text());
            case "h2" -> new Chapter.ContentBlock(Chapter.ContentBlock.BlockType.HEADING_2, el.text());
            case "h3" -> new Chapter.ContentBlock(Chapter.ContentBlock.BlockType.HEADING_3, el.text());
            case "h4" -> new Chapter.ContentBlock(Chapter.ContentBlock.BlockType.HEADING_4, el.text());
            case "h5" -> new Chapter.ContentBlock(Chapter.ContentBlock.BlockType.HEADING_5, el.text());
            case "h6" -> new Chapter.ContentBlock(Chapter.ContentBlock.BlockType.HEADING_6, el.text());
            case "p"  -> new Chapter.ContentBlock(Chapter.ContentBlock.BlockType.PARAGRAPH, el.text());
            case "blockquote" -> new Chapter.ContentBlock(Chapter.ContentBlock.BlockType.BLOCKQUOTE, el.text());
            case "pre", "code" -> new Chapter.ContentBlock(Chapter.ContentBlock.BlockType.CODE_BLOCK, el.text());
            case "hr" -> new Chapter.ContentBlock(Chapter.ContentBlock.BlockType.HORIZONTAL_RULE, "");
            case "ul" -> {
                Chapter.ContentBlock b = new Chapter.ContentBlock(Chapter.ContentBlock.BlockType.UNORDERED_LIST, "");
                List<String> items = new ArrayList<>();
                el.select("li").forEach(li -> items.add(li.text()));
                b.setListItems(items);
                yield b;
            }
            case "ol" -> {
                Chapter.ContentBlock b = new Chapter.ContentBlock(Chapter.ContentBlock.BlockType.ORDERED_LIST, "");
                List<String> items = new ArrayList<>();
                el.select("li").forEach(li -> items.add(li.text()));
                b.setListItems(items);
                yield b;
            }
            case "table" -> {
                Chapter.ContentBlock b = new Chapter.ContentBlock(Chapter.ContentBlock.BlockType.TABLE, "");
                List<List<String>> rows = new ArrayList<>();
                el.select("tr").forEach(tr -> {
                    List<String> cells = new ArrayList<>();
                    tr.select("td,th").forEach(cell -> cells.add(cell.text()));
                    if (!cells.isEmpty()) rows.add(cells);
                });
                b.setTableRows(rows);
                yield b;
            }
            default -> {
                String text = el.text().trim();
                yield text.isEmpty() ? null
                        : new Chapter.ContentBlock(Chapter.ContentBlock.BlockType.PARAGRAPH, text);
            }
        };

        if (block != null) {
            chapter.addContentBlock(block);
            if (block.getContent() != null && !block.getContent().isBlank()) {
                plainText.append(block.getContent()).append("\n");
            }
        }
    }
}
