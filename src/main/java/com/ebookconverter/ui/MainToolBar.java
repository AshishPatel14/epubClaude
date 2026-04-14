package com.ebookconverter.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionListener;

/**
 * Slim application toolbar — quick-action buttons for power users.
 */
public class MainToolBar extends JToolBar {

    private final MainFrame frame;

    public MainToolBar(MainFrame frame) {
        this.frame = frame;
        setFloatable(false);
        setRollover(true);
        setBackground(new Color(20, 30, 50));
        setOpaque(true);
        setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(35, 50, 80)));
        setPreferredSize(new Dimension(0, 40));
        buildButtons();
    }

    private void buildButtons() {
        addSpacer(8);
        add(tbButton("Open File",      e -> frame.showCard(MainFrame.CARD_SINGLE)));
        add(tbButton("Batch Convert",  e -> frame.showCard(MainFrame.CARD_BATCH)));
        add(tbButton("Queue",          e -> frame.showCard(MainFrame.CARD_QUEUE)));
        addSeparator(new Dimension(12, 24));
        add(tbButton("Folder Watch",   e -> frame.showCard(MainFrame.CARD_WATCHER)));
        add(tbButton("History",        e -> frame.showCard(MainFrame.CARD_HISTORY)));
        addSeparator(new Dimension(12, 24));
        add(tbButton("Settings",       e -> frame.showCard(MainFrame.CARD_SETTINGS)));
        addSpacer(8);
    }

    private JButton tbButton(String text, ActionListener action) {
        JButton b = new JButton(text);
        b.setFont(UIConstants.FONT_SMALL);
        b.setForeground(new Color(203, 213, 225));
        b.setBackground(new Color(30, 42, 64));
        b.setOpaque(true);
        b.setBorderPainted(false);
        b.setFocusPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setBorder(BorderFactory.createEmptyBorder(5, 14, 5, 14));
        b.addActionListener(action);
        b.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseEntered(java.awt.event.MouseEvent e) {
                b.setBackground(new Color(45, 63, 98)); b.repaint();
            }
            @Override public void mouseExited(java.awt.event.MouseEvent e) {
                b.setBackground(new Color(30, 42, 64)); b.repaint();
            }
        });
        return b;
    }

    private void addSpacer(int width) {
        add(Box.createHorizontalStrut(width));
    }
}
