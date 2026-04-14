package com.ebookconverter.ui;

import javax.swing.*;
import javax.swing.border.AbstractBorder;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;

/**
 * Central design-token registry for the enterprise UI.
 * All colours, fonts, and factory helpers live here.
 */
public final class UIConstants {
    private UIConstants() {}

    // ── Sidebar ──────────────────────────────────────────────────────────────
    public static final Color SIDEBAR_BG     = new Color(12, 20, 35);
    public static final Color SIDEBAR_HOVER  = new Color(25, 38, 60);
    public static final Color SIDEBAR_ACTIVE = new Color(23, 48, 112);
    public static final Color SIDEBAR_ACCENT = new Color(59, 130, 246);
    public static final Color SIDEBAR_TEXT   = new Color(203, 213, 225);
    public static final Color SIDEBAR_MUTED  = new Color(100, 116, 139);
    public static final Color SIDEBAR_DIV    = new Color(30, 42, 64);

    // ── Content ───────────────────────────────────────────────────────────────
    public static final Color CONTENT_BG     = new Color(241, 245, 249);
    public static final Color CARD_BG        = Color.WHITE;
    public static final Color CARD_BORDER    = new Color(226, 232, 240);
    public static final Color HEADER_BG      = new Color(12, 20, 35);

    // ── Text ──────────────────────────────────────────────────────────────────
    public static final Color TEXT_PRIMARY   = new Color(15, 23, 42);
    public static final Color TEXT_SECONDARY = new Color(71, 85, 105);
    public static final Color TEXT_MUTED     = new Color(148, 163, 184);
    public static final Color TEXT_ON_DARK   = new Color(248, 250, 252);

    // ── Accent palette ────────────────────────────────────────────────────────
    public static final Color CLR_BLUE    = new Color(59, 130, 246);
    public static final Color CLR_INDIGO  = new Color(99, 102, 241);
    public static final Color CLR_GREEN   = new Color(16, 185, 129);
    public static final Color CLR_AMBER   = new Color(245, 158, 11);
    public static final Color CLR_RED     = new Color(239, 68, 68);
    public static final Color CLR_PURPLE  = new Color(139, 92, 246);
    public static final Color CLR_TEAL    = new Color(20, 184, 166);
    public static final Color CLR_SLATE   = new Color(100, 116, 139);
    public static final Color CLR_ROSE    = new Color(244, 63, 94);

    // ── Badge ─────────────────────────────────────────────────────────────────
    public static final Color BADGE_OK_BG   = new Color(209, 250, 229);
    public static final Color BADGE_OK_FG   = new Color(6, 95, 70);
    public static final Color BADGE_ERR_BG  = new Color(254, 226, 226);
    public static final Color BADGE_ERR_FG  = new Color(153, 27, 27);
    public static final Color BADGE_WARN_BG = new Color(254, 243, 199);
    public static final Color BADGE_WARN_FG = new Color(120, 53, 15);
    public static final Color BADGE_INFO_BG = new Color(219, 234, 254);
    public static final Color BADGE_INFO_FG = new Color(29, 78, 216);
    public static final Color BADGE_GREY_BG = new Color(241, 245, 249);
    public static final Color BADGE_GREY_FG = new Color(71, 85, 105);

    // ── Fonts ─────────────────────────────────────────────────────────────────
    public static final Font FONT_HEADING    = new Font("Segoe UI", Font.BOLD, 15);
    public static final Font FONT_SUBHEADING = new Font("Segoe UI", Font.BOLD, 13);
    public static final Font FONT_BODY       = new Font("Segoe UI", Font.PLAIN, 13);
    public static final Font FONT_SMALL      = new Font("Segoe UI", Font.PLAIN, 11);
    public static final Font FONT_METRIC     = new Font("Segoe UI", Font.BOLD, 38);
    public static final Font FONT_METRIC_SM  = new Font("Segoe UI", Font.PLAIN, 11);
    public static final Font FONT_MONO       = new Font("Consolas", Font.PLAIN, 12);
    public static final Font FONT_NAV        = new Font("Segoe UI", Font.PLAIN, 13);
    public static final Font FONT_NAV_BOLD   = new Font("Segoe UI", Font.BOLD, 13);
    public static final Font FONT_NAV_SECT   = new Font("Segoe UI", Font.BOLD, 10);

    // ── Dimensions ────────────────────────────────────────────────────────────
    public static final int SIDEBAR_W      = 280;
    public static final int PANEL_HEADER_H = 54;
    public static final int CARD_ARC       = 8;
    public static final int ROW_H          = 38;
    public static final int NAV_ITEM_H     = 42;

    // ═══════════════════════════════════════════════════════════════════════════
    //  Factory helpers
    // ═══════════════════════════════════════════════════════════════════════════

    /** Dark header bar for each content panel */
    public static JPanel panelHeader(String title, String subtitle) {
        JPanel h = new JPanel(new BorderLayout(0, 2));
        h.setBackground(HEADER_BG);
        h.setBorder(BorderFactory.createEmptyBorder(0, 26, 0, 26));
        h.setPreferredSize(new Dimension(0, PANEL_HEADER_H));

        JLabel t = new JLabel(title);
        t.setFont(FONT_HEADING);
        t.setForeground(TEXT_ON_DARK);

        if (subtitle != null && !subtitle.isEmpty()) {
            JLabel s = new JLabel(subtitle);
            s.setFont(FONT_SMALL);
            s.setForeground(SIDEBAR_MUTED);
            JPanel col = new JPanel();
            col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
            col.setOpaque(false);
            col.add(t);
            col.add(s);
            h.add(col, BorderLayout.CENTER);
        } else {
            h.add(t, BorderLayout.CENTER);
        }
        return h;
    }

    /** White rounded card panel (padding included) */
    public static JPanel card() {
        JPanel p = new JPanel();
        p.setBackground(CARD_BG);
        p.setBorder(BorderFactory.createCompoundBorder(
            new RoundedLineBorder(CARD_BORDER, CARD_ARC),
            BorderFactory.createEmptyBorder(16, 20, 16, 20)
        ));
        return p;
    }

    /** Metric KPI card with top-accent bar */
    public static JPanel metricCard(String title, Color accent, JLabel valueLbl) {
        JPanel card = new JPanel(new BorderLayout(0, 0));
        card.setBackground(CARD_BG);
        card.setBorder(new RoundedLineBorder(CARD_BORDER, CARD_ARC));

        JPanel bar = new JPanel();
        bar.setBackground(accent);
        bar.setPreferredSize(new Dimension(0, 4));
        card.add(bar, BorderLayout.NORTH);

        JPanel body = new JPanel(new BorderLayout(0, 6));
        body.setOpaque(false);
        body.setBorder(BorderFactory.createEmptyBorder(16, 22, 16, 22));

        JLabel lbl = new JLabel(title.toUpperCase());
        lbl.setFont(FONT_METRIC_SM);
        lbl.setForeground(TEXT_SECONDARY);

        valueLbl.setFont(FONT_METRIC);
        valueLbl.setForeground(TEXT_PRIMARY);

        body.add(lbl, BorderLayout.NORTH);
        body.add(valueLbl, BorderLayout.CENTER);
        card.add(body, BorderLayout.CENTER);
        return card;
    }

    /** Filled primary blue button */
    public static JButton primaryButton(String text) {
        JButton b = new JButton(text);
        b.setFont(FONT_SUBHEADING);
        b.setBackground(CLR_BLUE);
        b.setForeground(Color.WHITE);
        b.setOpaque(true);
        b.setBorderPainted(false);
        b.setFocusPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setBorder(BorderFactory.createEmptyBorder(9, 24, 9, 24));
        return b;
    }

    /** Outlined secondary button */
    public static JButton outlineButton(String text) {
        JButton b = new JButton(text);
        b.setFont(FONT_BODY);
        b.setBackground(CARD_BG);
        b.setForeground(TEXT_PRIMARY);
        b.setOpaque(true);
        b.setFocusPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(CARD_BORDER, 1),
            BorderFactory.createEmptyBorder(7, 18, 7, 18)
        ));
        return b;
    }

    /** Danger (red) button */
    public static JButton dangerButton(String text) {
        JButton b = new JButton(text);
        b.setFont(FONT_SUBHEADING);
        b.setBackground(CLR_RED);
        b.setForeground(Color.WHITE);
        b.setOpaque(true);
        b.setBorderPainted(false);
        b.setFocusPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setBorder(BorderFactory.createEmptyBorder(9, 24, 9, 24));
        return b;
    }

    /** Success (green) button */
    public static JButton successButton(String text) {
        JButton b = new JButton(text);
        b.setFont(FONT_SUBHEADING);
        b.setBackground(CLR_GREEN);
        b.setForeground(Color.WHITE);
        b.setOpaque(true);
        b.setBorderPainted(false);
        b.setFocusPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setBorder(BorderFactory.createEmptyBorder(9, 24, 9, 24));
        return b;
    }

    /** Apply enterprise table styling */
    public static void styleTable(JTable table) {
        table.setFont(FONT_BODY);
        table.setRowHeight(ROW_H);
        table.setShowGrid(false);
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setSelectionBackground(new Color(219, 234, 254));
        table.setSelectionForeground(TEXT_PRIMARY);
        table.setBackground(CARD_BG);
        table.setFillsViewportHeight(true);
        table.getTableHeader().setFont(FONT_SUBHEADING);
        table.getTableHeader().setBackground(new Color(248, 250, 252));
        table.getTableHeader().setForeground(TEXT_SECONDARY);
        table.getTableHeader().setBorder(
            BorderFactory.createMatteBorder(0, 0, 2, 0, CARD_BORDER));
        table.getTableHeader().setPreferredSize(new Dimension(0, 36));
    }

    /** Scroll pane matching card style */
    public static JScrollPane tableScrollPane(JComponent view) {
        JScrollPane sp = new JScrollPane(view);
        sp.setBorder(new RoundedLineBorder(CARD_BORDER, CARD_ARC));
        sp.getViewport().setBackground(CARD_BG);
        return sp;
    }

    /** Styled text field */
    public static JTextField styledField(String placeholder) {
        JTextField f = new JTextField();
        f.setFont(FONT_BODY);
        f.setToolTipText(placeholder);
        f.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(CARD_BORDER, 1),
            BorderFactory.createEmptyBorder(6, 10, 6, 10)
        ));
        return f;
    }

    // ═══════════════════════════════════════════════════════════════════════════
    //  Borders
    // ═══════════════════════════════════════════════════════════════════════════

    /** Anti-aliased rounded border */
    public static class RoundedLineBorder extends AbstractBorder {
        private final Color color;
        private final int arc;

        public RoundedLineBorder(Color color, int arc) {
            this.color = color;
            this.arc   = arc;
        }

        @Override
        public void paintBorder(Component c, Graphics g, int x, int y, int w, int h) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(color);
            g2.draw(new RoundRectangle2D.Float(x + .5f, y + .5f, w - 1, h - 1, arc * 2f, arc * 2f));
            g2.dispose();
        }

        @Override public Insets getBorderInsets(Component c)               { return new Insets(1,1,1,1); }
        @Override public Insets getBorderInsets(Component c, Insets insets){ insets.set(1,1,1,1); return insets; }
    }
}
