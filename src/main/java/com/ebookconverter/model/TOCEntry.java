package com.ebookconverter.model;

import java.util.ArrayList;
import java.util.List;

/**
 * A single entry in the table of contents tree.
 */
public class TOCEntry {

    private String id;
    private String title;
    private String href;          // relative path to content
    private String fragmentId;    // anchor fragment if any
    private int playOrder;        // NCX playOrder
    private int depth;
    private TOCEntry parent;
    private List<TOCEntry> children = new ArrayList<>();

    public TOCEntry() {}

    public TOCEntry(String title, String href) {
        this.title = title;
        this.href = href;
    }

    public void addChild(TOCEntry child) {
        child.setParent(this);
        child.setDepth(this.depth + 1);
        children.add(child);
    }

    public boolean isLeaf() {
        return children.isEmpty();
    }

    public boolean isRoot() {
        return parent == null;
    }

    // ---- Getters/Setters ----

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getHref() { return href; }
    public void setHref(String href) { this.href = href; }

    public String getFragmentId() { return fragmentId; }
    public void setFragmentId(String fragmentId) { this.fragmentId = fragmentId; }

    public int getPlayOrder() { return playOrder; }
    public void setPlayOrder(int playOrder) { this.playOrder = playOrder; }

    public int getDepth() { return depth; }
    public void setDepth(int depth) { this.depth = depth; }

    public TOCEntry getParent() { return parent; }
    public void setParent(TOCEntry parent) { this.parent = parent; }

    public List<TOCEntry> getChildren() { return children; }
    public void setChildren(List<TOCEntry> children) { this.children = children; }

    @Override
    public String toString() {
        return "TOCEntry{title='" + title + "', href='" + href + "', depth=" + depth + "}";
    }
}
