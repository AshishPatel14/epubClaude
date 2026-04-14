package com.ebookconverter.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Represents a chapter or top-level content section of a book.
 * Content is stored as structured paragraphs, tables, and images.
 */
public class Chapter {

    private String id;
    private String title;
    private String href;
    private int order;
    private String rawHtml;       // original HTML/XHTML content (may be large)
    private String plainText;     // extracted plain text
    private List<ContentBlock> contentBlocks = new ArrayList<>();
    private List<BookImage> inlineImages = new ArrayList<>();
    private String cssClass;
    private boolean isNavigationDocument;

    public Chapter() {}

    public Chapter(String id, String title, String href) {
        this.id = id;
        this.title = title;
        this.href = href;
    }

    public void addContentBlock(ContentBlock block) {
        contentBlocks.add(block);
    }

    public void addInlineImage(BookImage image) {
        inlineImages.add(image);
    }

    // ---- Getters/Setters ----

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getHref() { return href; }
    public void setHref(String href) { this.href = href; }

    public int getOrder() { return order; }
    public void setOrder(int order) { this.order = order; }

    public String getRawHtml() { return rawHtml; }
    public void setRawHtml(String rawHtml) { this.rawHtml = rawHtml; }

    public String getPlainText() { return plainText; }
    public void setPlainText(String plainText) { this.plainText = plainText; }

    public List<ContentBlock> getContentBlocks() { return contentBlocks; }
    public void setContentBlocks(List<ContentBlock> contentBlocks) { this.contentBlocks = contentBlocks; }

    public List<BookImage> getInlineImages() { return inlineImages; }
    public void setInlineImages(List<BookImage> inlineImages) { this.inlineImages = inlineImages; }

    public String getCssClass() { return cssClass; }
    public void setCssClass(String cssClass) { this.cssClass = cssClass; }

    public boolean isNavigationDocument() { return isNavigationDocument; }
    public void setNavigationDocument(boolean navigationDocument) { isNavigationDocument = navigationDocument; }

    @Override
    public String toString() {
        return "Chapter{id='" + id + "', title='" + title + "', order=" + order + "}";
    }

    /**
     * Structural content unit within a chapter.
     */
    public static class ContentBlock {

        public enum BlockType {
            HEADING_1, HEADING_2, HEADING_3, HEADING_4, HEADING_5, HEADING_6,
            PARAGRAPH, BLOCKQUOTE, ORDERED_LIST, UNORDERED_LIST,
            TABLE, IMAGE, CODE_BLOCK, HORIZONTAL_RULE, FOOTNOTE, ASIDE
        }

        private BlockType type;
        private String content;
        private List<String> listItems;   // for list blocks
        private List<List<String>> tableRows; // for table blocks
        private String imageRef;          // image id for IMAGE blocks
        private String htmlAttributes;    // CSS class / id

        public ContentBlock(BlockType type, String content) {
            this.type = type;
            this.content = content;
        }

        public BlockType getType() { return type; }
        public void setType(BlockType type) { this.type = type; }

        public String getContent() { return content; }
        public void setContent(String content) { this.content = content; }

        public List<String> getListItems() { return listItems; }
        public void setListItems(List<String> listItems) { this.listItems = listItems; }

        public List<List<String>> getTableRows() { return tableRows; }
        public void setTableRows(List<List<String>> tableRows) { this.tableRows = tableRows; }

        public String getImageRef() { return imageRef; }
        public void setImageRef(String imageRef) { this.imageRef = imageRef; }

        public String getHtmlAttributes() { return htmlAttributes; }
        public void setHtmlAttributes(String htmlAttributes) { this.htmlAttributes = htmlAttributes; }
    }
}
