package com.ebookconverter.ui;

import javax.swing.*;
import java.awt.*;

/**
 * Professional bottom status strip: message | progress | job count | memory.
 */
public class StatusBar extends JPanel {

    private final JLabel  messageLabel;
    private final JLabel  memoryLabel;
    private final JLabel  jobCountLabel;
    private final JProgressBar progressBar;
    private       Timer   memoryTimer;

    private static final Color BG      = new Color(15, 23, 42);
    private static final Color FG_DIM  = new Color(100, 116, 139);
    private static final Color FG_OK   = new Color(203, 213, 225);

    public StatusBar() {
        setLayout(new BorderLayout(0, 0));
        setBackground(BG);
        setPreferredSize(new Dimension(0, 28));
        setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, new Color(30, 42, 64)));

        // Left: status message with small indicator dot
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        left.setOpaque(false);

        JLabel dot = new JLabel("\u25CF");   // filled circle
        dot.setForeground(UIConstants.CLR_GREEN);
        dot.setFont(new Font("Segoe UI", Font.PLAIN, 9));

        messageLabel = new JLabel("Ready");
        messageLabel.setFont(UIConstants.FONT_SMALL);
        messageLabel.setForeground(FG_OK);

        left.add(dot);
        left.add(messageLabel);

        // Right: progress + job count + memory
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        right.setOpaque(false);

        progressBar = new JProgressBar(0, 100);
        progressBar.setPreferredSize(new Dimension(140, 12));
        progressBar.setVisible(false);
        progressBar.setStringPainted(false);
        progressBar.setForeground(UIConstants.CLR_BLUE);
        progressBar.setBackground(new Color(30, 42, 64));
        progressBar.setBorder(BorderFactory.createEmptyBorder());

        jobCountLabel = new JLabel("Jobs: 0 active");
        jobCountLabel.setFont(UIConstants.FONT_SMALL);
        jobCountLabel.setForeground(FG_DIM);

        JLabel sep1 = separator();
        JLabel sep2 = separator();

        memoryLabel = new JLabel("Mem: --");
        memoryLabel.setFont(new Font("Consolas", Font.PLAIN, 11));
        memoryLabel.setForeground(FG_DIM);

        right.add(progressBar);
        right.add(sep1);
        right.add(jobCountLabel);
        right.add(sep2);
        right.add(memoryLabel);

        add(left,  BorderLayout.CENTER);
        add(right, BorderLayout.EAST);

        startMemoryMonitor();
    }

    private JLabel separator() {
        JLabel s = new JLabel("|");
        s.setFont(UIConstants.FONT_SMALL);
        s.setForeground(new Color(40, 55, 80));
        return s;
    }

    private void startMemoryMonitor() {
        memoryTimer = new Timer(3000, e -> updateMemory());
        memoryTimer.start();
    }

    private void updateMemory() {
        Runtime rt   = Runtime.getRuntime();
        long used    = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024);
        long max     = rt.maxMemory() / (1024 * 1024);
        memoryLabel.setText(String.format("Mem: %dM / %dM", used, max));
        double ratio = max > 0 ? (double) used / max : 0;
        memoryLabel.setForeground(ratio > 0.80 ? UIConstants.CLR_AMBER : FG_DIM);
    }

    public void setMessage(String message) {
        SwingUtilities.invokeLater(() -> messageLabel.setText(message));
    }

    public void setProgress(int percent, boolean visible) {
        SwingUtilities.invokeLater(() -> {
            progressBar.setValue(percent);
            progressBar.setVisible(visible);
        });
    }

    public void hideProgress() {
        SwingUtilities.invokeLater(() -> progressBar.setVisible(false));
    }

    public void setJobCount(int active, int total) {
        SwingUtilities.invokeLater(() ->
            jobCountLabel.setText(active + " active / " + total + " total"));
    }
}
