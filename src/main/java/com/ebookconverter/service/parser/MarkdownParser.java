package com.ebookconverter.service.parser;

import com.ebookconverter.model.*;
import com.ebookconverter.model.enums.InputFormat;
import com.vladsch.flexmark.ast.*;
import com.vladsch.flexmark.parser.Parser;
import com.vladsch.flexmark.util.ast.Node;
import com.vladsch.flexmark.util.data.MutableDataSet;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Parser for Markdown files using flexmark-java.
 */
public class MarkdownParser extends AbstractParser {

    @Override
    public Set<InputFormat> getSupportedFormats() {
        return Set.of(InputFormat.MARKDOWN);
    }

    @Override
    public boolean canParse(Path filePath) {
        String ext = getExtension(filePath);
        return "md".equals(ext) || "markdown".equals(ext) || "mkd".equals(ext);
    }

    @Override
    public Book parse(Path filePath) {
        log.info("Parsing Markdown: {}", filePath);
        Book book = createBookShell(filePath);
        book.setSourceFormat(InputFormat.MARKDOWN);

        try {
            String content = Files.readString(filePath, StandardCharsets.UTF_8);

            // Parse YAML front matter if present
            content = parseFrontMatter(content, book);

            MutableDataSet options = new MutableDataSet();
            Parser parser = Parser.builder(options).build();
            Node document = parser.parse(content);

            Chapter currentChapter = null;
            int chapterIndex = 0;

            for (Node node : document.getChildren()) {
                if (node instanceof Heading heading) {
                    String headingText = heading.getText().toString();
                    int level = heading.getLevel();

                    if (level <= 2) {
                        if (currentChapter != null) book.addChapter(currentChapter);
                        chapterIndex++;
                        currentChapter = new Chapter("ch-" + chapterIndex, headingText, "ch-" + chapterIndex);
                        currentChapter.setPlainText("");
                    }

                    if (currentChapter == null) {
                        currentChapter = new Chapter("ch-1", headingText, "ch-1");
                        currentChapter.setPlainText("");
                    }

                    Chapter.ContentBlock.BlockType blockType = switch (level) {
                        case 1 -> Chapter.ContentBlock.BlockType.HEADING_1;
                        case 2 -> Chapter.ContentBlock.BlockType.HEADING_2;
                        case 3 -> Chapter.ContentBlock.BlockType.HEADING_3;
                        case 4 -> Chapter.ContentBlock.BlockType.HEADING_4;
                        case 5 -> Chapter.ContentBlock.BlockType.HEADING_5;
                        default -> Chapter.ContentBlock.BlockType.HEADING_6;
                    };
                    currentChapter.addContentBlock(new Chapter.ContentBlock(blockType, headingText));

                } else if (node instanceof Paragraph para) {
                    if (currentChapter == null) {
                        currentChapter = new Chapter("ch-1", "Content", "ch-1");
                        currentChapter.setPlainText("");
                    }
                    String text = para.getContentChars().toString();
                    currentChapter.addContentBlock(
                            new Chapter.ContentBlock(Chapter.ContentBlock.BlockType.PARAGRAPH, text));
                    currentChapter.setPlainText(currentChapter.getPlainText() + text + "\n");

                } else if (node instanceof BulletList || node instanceof OrderedList) {
                    if (currentChapter == null) {
                        currentChapter = new Chapter("ch-1", "Content", "ch-1");
                    }
                    Chapter.ContentBlock.BlockType listType = node instanceof BulletList
                            ? Chapter.ContentBlock.BlockType.UNORDERED_LIST
                            : Chapter.ContentBlock.BlockType.ORDERED_LIST;
                    Chapter.ContentBlock block = new Chapter.ContentBlock(listType, "");
                    List<String> items = new ArrayList<>();
                    for (Node child : node.getChildren()) {
                        if (child instanceof ListItem li) {
                            items.add(li.getContentChars().toString().trim());
                        }
                    }
                    block.setListItems(items);
                    currentChapter.addContentBlock(block);

                } else if (node instanceof FencedCodeBlock codeBlock) {
                    if (currentChapter == null) {
                        currentChapter = new Chapter("ch-1", "Content", "ch-1");
                    }
                    currentChapter.addContentBlock(
                            new Chapter.ContentBlock(Chapter.ContentBlock.BlockType.CODE_BLOCK,
                                    codeBlock.getContentChars().toString()));

                } else if (node instanceof BlockQuote quote) {
                    if (currentChapter == null) {
                        currentChapter = new Chapter("ch-1", "Content", "ch-1");
                    }
                    currentChapter.addContentBlock(
                            new Chapter.ContentBlock(Chapter.ContentBlock.BlockType.BLOCKQUOTE,
                                    quote.getContentChars().toString()));
                }
            }

            if (currentChapter != null) book.addChapter(currentChapter);

        } catch (IOException e) {
            log.error("Failed to parse Markdown {}: {}", filePath, e.getMessage());
            book.setCorrupt(true);
            book.addWarning("Markdown parse error: " + e.getMessage());
        }

        applyFallbackMetadata(book, filePath);
        book.setParsed(true);
        return book;
    }

    private String parseFrontMatter(String content, Book book) {
        if (!content.startsWith("---")) return content;
        int end = content.indexOf("---", 3);
        if (end < 0) return content;

        String frontMatter = content.substring(3, end).trim();
        for (String line : frontMatter.split("\n")) {
            String[] parts = line.split(":", 2);
            if (parts.length == 2) {
                String key = parts[0].trim().toLowerCase();
                String value = parts[1].trim().replaceAll("^\"|\"$", "");
                switch (key) {
                    case "title"     -> book.getMetadata().setTitle(value);
                    case "author"    -> book.getMetadata().addAuthor(value);
                    case "date"      -> {} // could parse date
                    case "language"  -> book.getMetadata().setLanguage(value);
                    case "publisher" -> book.getMetadata().setPublisher(value);
                    default          -> book.getMetadata().addCustomField(key, value);
                }
            }
        }
        return content.substring(end + 3).trim();
    }
}
