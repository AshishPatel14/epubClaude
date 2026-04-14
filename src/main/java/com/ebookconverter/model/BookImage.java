package com.ebookconverter.model;

/**
 * Represents an image resource within a book.
 */
public class BookImage {

    private String id;
    private String href;          // path inside archive or filesystem
    private String mimeType;
    private String altText;
    private String caption;
    private byte[] data;          // loaded lazily; may be null if large
    private String tempFilePath;  // on-disk temp path for large images
    private int width;
    private int height;
    private long sizeBytes;
    private boolean isCoverImage;
    private boolean hasMissingAltText;

    public BookImage() {}

    public BookImage(String id, String href, String mimeType) {
        this.id = id;
        this.href = href;
        this.mimeType = mimeType;
    }

    // ---- Getters/Setters ----

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getHref() { return href; }
    public void setHref(String href) { this.href = href; }

    public String getMimeType() { return mimeType; }
    public void setMimeType(String mimeType) { this.mimeType = mimeType; }

    public String getAltText() { return altText; }
    public void setAltText(String altText) { this.altText = altText; }

    public String getCaption() { return caption; }
    public void setCaption(String caption) { this.caption = caption; }

    public byte[] getData() { return data; }
    public void setData(byte[] data) { this.data = data; }

    public String getTempFilePath() { return tempFilePath; }
    public void setTempFilePath(String tempFilePath) { this.tempFilePath = tempFilePath; }

    public int getWidth() { return width; }
    public void setWidth(int width) { this.width = width; }

    public int getHeight() { return height; }
    public void setHeight(int height) { this.height = height; }

    public long getSizeBytes() { return sizeBytes; }
    public void setSizeBytes(long sizeBytes) { this.sizeBytes = sizeBytes; }

    public boolean isCoverImage() { return isCoverImage; }
    public void setCoverImage(boolean coverImage) { isCoverImage = coverImage; }

    public boolean isHasMissingAltText() { return hasMissingAltText; }
    public void setHasMissingAltText(boolean hasMissingAltText) { this.hasMissingAltText = hasMissingAltText; }

    public boolean hasData() {
        return data != null && data.length > 0;
    }

    @Override
    public String toString() {
        return "BookImage{id='" + id + "', href='" + href + "', mimeType='" + mimeType + "'}";
    }
}
