package com.ebookconverter.ui.panel;

import com.ebookconverter.model.ConversionJob;
import com.ebookconverter.model.enums.ConversionStatus;
import com.ebookconverter.service.queue.ConversionQueueManager;
import com.ebookconverter.ui.MainFrame;
import com.ebookconverter.ui.UIConstants;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import java.awt.*;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Dashboard: KPI metric cards + recent-jobs table + quick actions.
 */
public class DashboardPanel extends JPanel {

    private final MainFrame mainFrame;
    private final ConversionQueueManager queueManager;

    private JLabel totalLbl;
    private JLabel completedLbl;
    private JLabel failedLbl;
    private JLabel activeLbl;
    private DefaultTableModel recentModel;
    private JTable recentTable;
    private Timer refreshTimer;

    private static final String[] RECENT_COLS = {"File", "Format", "Status", "Started"};

    public DashboardPanel(MainFrame mainFrame, ConversionQueueManager queueManager) {
        this.mainFrame    = mainFrame;
        this.queueManager = queueManager;
        setLayout(new BorderLayout());
        setBackground(UIConstants.CONTENT_BG);
        buildUI();
        startRefreshTimer();
    }

    // ─── Build ────────────────────────────────────────────────────────────────

    private void buildUI() {
        add(UIConstants.panelHeader("Dashboard",
                "Overview of conversion activity and system health"), BorderLayout.NORTH);

        JScrollPane scroll = new JScrollPane(buildContent());
        scroll.setBorder(null);
        scroll.getViewport().setBackground(UIConstants.CONTENT_BG);
        add(scroll, BorderLayout.CENTER);
    }

    private JPanel buildContent() {
        JPanel content = new JPanel();
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setBackground(UIConstants.CONTENT_BG);
        content.setBorder(BorderFactory.createEmptyBorder(24, 24, 24, 24));

        content.add(buildMetricsRow());
        content.add(Box.createVerticalStrut(20));
        content.add(buildLowerSection());
        return content;
    }

    // ── KPI metric cards ──────────────────────────────────────────────────────

    private JPanel buildMetricsRow() {
        JPanel row = new JPanel(new GridLayout(1, 4, 16, 0));
        row.setOpaque(false);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 110));

        totalLbl     = valueLabel("0");
        completedLbl = valueLabel("0");
        failedLbl    = valueLabel("0");
        activeLbl    = valueLabel("0");

        row.add(UIConstants.metricCard("Total Jobs",  UIConstants.CLR_BLUE,   totalLbl));
        row.add(UIConstants.metricCard("Completed",   UIConstants.CLR_GREEN,  completedLbl));
        row.add(UIConstants.metricCard("Failed",      UIConstants.CLR_RED,    failedLbl));
        row.add(UIConstants.metricCard("Active Now",  UIConstants.CLR_AMBER,  activeLbl));
        return row;
    }

    private JLabel valueLabel(String text) {
        JLabel l = new JLabel(text);
        l.setFont(UIConstants.FONT_METRIC);
        l.setForeground(UIConstants.TEXT_PRIMARY);
        return l;
    }

    // ── Lower section: recent jobs + quick actions ─────────────────────────────

    private JPanel buildLowerSection() {
        JPanel row = new JPanel(new GridLayout(1, 2, 16, 0));
        row.setOpaque(false);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));

        row.add(buildRecentJobsCard());
        row.add(buildQuickActionsCard());
        return row;
    }

    private JPanel buildRecentJobsCard() {
        JPanel card = new JPanel(new BorderLayout(0, 12));
        card.setBackground(UIConstants.CARD_BG);
        card.setBorder(BorderFactory.createCompoundBorder(
            new UIConstants.RoundedLineBorder(UIConstants.CARD_BORDER, UIConstants.CARD_ARC),
            BorderFactory.createEmptyBorder(18, 20, 18, 20)
        ));

        JPanel header = sectionHeader("Recent Jobs");
        card.add(header, BorderLayout.NORTH);

        recentModel = new DefaultTableModel(RECENT_COLS, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        recentTable = new JTable(recentModel);
        UIConstants.styleTable(recentTable);
        recentTable.getColumnModel().getColumn(0).setPreferredWidth(260);
        recentTable.getColumnModel().getColumn(1).setPreferredWidth(90);
        recentTable.getColumnModel().getColumn(2).setPreferredWidth(140);
        recentTable.getColumnModel().getColumn(3).setPreferredWidth(90);
        recentTable.getColumnModel().getColumn(2).setCellRenderer(new StatusBadgeRenderer());
        recentTable.setRowHeight(UIConstants.ROW_H);

        JScrollPane sp = new JScrollPane(recentTable);
        sp.setBorder(BorderFactory.createLineBorder(UIConstants.CARD_BORDER, 1));
        sp.getViewport().setBackground(UIConstants.CARD_BG);
        card.add(sp, BorderLayout.CENTER);

        JButton viewAll = UIConstants.outlineButton("View All in History");
        viewAll.addActionListener(e -> mainFrame.showCard(MainFrame.CARD_HISTORY));
        JPanel foot = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        foot.setOpaque(false);
        foot.add(viewAll);
        card.add(foot, BorderLayout.SOUTH);
        return card;
    }

    private JPanel buildQuickActionsCard() {
        JPanel card = new JPanel(new BorderLayout(0, 12));
        card.setBackground(UIConstants.CARD_BG);
        card.setBorder(BorderFactory.createCompoundBorder(
            new UIConstants.RoundedLineBorder(UIConstants.CARD_BORDER, UIConstants.CARD_ARC),
            BorderFactory.createEmptyBorder(18, 20, 18, 20)
        ));
        card.add(sectionHeader("Quick Actions"), BorderLayout.NORTH);

        JPanel actions = new JPanel();
        actions.setLayout(new BoxLayout(actions, BoxLayout.Y_AXIS));
        actions.setOpaque(false);

        actions.add(actionRow("Convert Single File",
                "Open a single file for conversion",
                UIConstants.CLR_BLUE, MainFrame.CARD_SINGLE));
        actions.add(Box.createVerticalStrut(10));
        actions.add(actionRow("Batch Convert Folder",
                "Convert many files at once",
                UIConstants.CLR_INDIGO, MainFrame.CARD_BATCH));
        actions.add(Box.createVerticalStrut(10));
        actions.add(actionRow("Manage Queue",
                "View and control running jobs",
                UIConstants.CLR_TEAL, MainFrame.CARD_QUEUE));
        actions.add(Box.createVerticalStrut(10));
        actions.add(actionRow("Start Folder Watcher",
                "Auto-convert files dropped into a folder",
                UIConstants.CLR_ROSE, MainFrame.CARD_WATCHER));
        actions.add(Box.createVerticalStrut(10));
        actions.add(actionRow("Job History",
                "Browse completed and failed conversions",
                UIConstants.CLR_AMBER, MainFrame.CARD_HISTORY));
        actions.add(Box.createVerticalStrut(10));
        actions.add(actionRow("Settings",
                "Configure threads, tools, and preferences",
                UIConstants.CLR_SLATE, MainFrame.CARD_SETTINGS));

        card.add(actions, BorderLayout.CENTER);
        return card;
    }

    private JPanel actionRow(String title, String sub, Color accent, String card) {
        JPanel row = new JPanel(new BorderLayout(12, 0));
        row.setBackground(new Color(248, 250, 252));
        row.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 3, 0, 0, accent),
            BorderFactory.createEmptyBorder(10, 14, 10, 14)
        ));
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 60));
        row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        JPanel text = new JPanel(new BorderLayout(0, 2));
        text.setOpaque(false);

        JLabel t = new JLabel(title);
        t.setFont(UIConstants.FONT_SUBHEADING);
        t.setForeground(UIConstants.TEXT_PRIMARY);

        JLabel s = new JLabel(sub);
        s.setFont(UIConstants.FONT_SMALL);
        s.setForeground(UIConstants.TEXT_SECONDARY);

        text.add(t, BorderLayout.NORTH);
        text.add(s, BorderLayout.SOUTH);
        row.add(text, BorderLayout.CENTER);

        JLabel arrow = new JLabel("›");
        arrow.setFont(new Font("Segoe UI", Font.BOLD, 18));
        arrow.setForeground(UIConstants.TEXT_MUTED);
        row.add(arrow, BorderLayout.EAST);

        row.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) { mainFrame.showCard(card); }
            @Override public void mouseEntered(java.awt.event.MouseEvent e) {
                row.setBackground(new Color(239, 246, 255)); row.repaint();
            }
            @Override public void mouseExited(java.awt.event.MouseEvent e) {
                row.setBackground(new Color(248, 250, 252)); row.repaint();
            }
        });
        return row;
    }

    private JPanel sectionHeader(String text) {
        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        p.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, UIConstants.CARD_BORDER));

        JLabel lbl = new JLabel(text);
        lbl.setFont(UIConstants.FONT_SUBHEADING);
        lbl.setForeground(UIConstants.TEXT_PRIMARY);
        lbl.setBorder(BorderFactory.createEmptyBorder(0, 0, 10, 0));
        p.add(lbl, BorderLayout.WEST);
        return p;
    }

    // ─── Refresh ──────────────────────────────────────────────────────────────

    private void startRefreshTimer() {
        refreshTimer = new Timer(2000, e -> refreshStats());
        refreshTimer.start();
    }

    private void refreshStats() {
        List<ConversionJob> all = queueManager.getAllJobs();
        Map<ConversionStatus, Long> counts = all.stream()
                .collect(Collectors.groupingBy(ConversionJob::getStatus, Collectors.counting()));

        long completed = counts.getOrDefault(ConversionStatus.COMPLETED, 0L)
                       + counts.getOrDefault(ConversionStatus.COMPLETED_WITH_WARNINGS, 0L);
        long failed    = counts.getOrDefault(ConversionStatus.FAILED, 0L);
        long active    = all.stream().filter(j -> j.getStatus().isActive()).count();

        totalLbl.setText(String.valueOf(all.size()));
        completedLbl.setText(String.valueOf(completed));
        failedLbl.setText(String.valueOf(failed));
        activeLbl.setText(String.valueOf(active));

        recentModel.setRowCount(0);
        all.stream()
           .sorted((a, b) -> {
               if (a.getCreatedAt() == null) return 1;
               if (b.getCreatedAt() == null) return -1;
               return b.getCreatedAt().compareTo(a.getCreatedAt());
           })
           .limit(20)
           .forEach(job -> {
               String name   = job.getInputFile() != null ? job.getInputFile().getFileName().toString() : "?";
               String fmt    = job.getOutputFormat() != null ? job.getOutputFormat().getDisplayName() : "?";
               String status = job.getStatus() != null ? job.getStatus().getDisplayName() : "?";
               String time   = job.getCreatedAt() != null ? job.getCreatedAt().toString().substring(11, 19) : "--";
               recentModel.addRow(new Object[]{name, fmt, status, time});
           });
    }

    // ─── Status badge renderer ────────────────────────────────────────────────

    private static class StatusBadgeRenderer extends JLabel implements TableCellRenderer {
        StatusBadgeRenderer() {
            setOpaque(true);
            setHorizontalAlignment(CENTER);
            setFont(UIConstants.FONT_SMALL);
            setBorder(BorderFactory.createEmptyBorder(2, 10, 2, 10));
        }
        @Override
        public Component getTableCellRendererComponent(JTable t, Object val,
                boolean sel, boolean focus, int row, int col) {
            String s = val != null ? val.toString() : "";
            setText(s);
            if (sel) { setBackground(t.getSelectionBackground()); setForeground(t.getSelectionForeground()); return this; }
            switch (s) {
                case "Completed"               -> { setBackground(UIConstants.BADGE_OK_BG);   setForeground(UIConstants.BADGE_OK_FG); }
                case "Completed with Warnings" -> { setBackground(UIConstants.BADGE_WARN_BG); setForeground(UIConstants.BADGE_WARN_FG); }
                case "Failed"                  -> { setBackground(UIConstants.BADGE_ERR_BG);  setForeground(UIConstants.BADGE_ERR_FG); }
                case "Converting", "Parsing", "Queued" -> { setBackground(UIConstants.BADGE_INFO_BG); setForeground(UIConstants.BADGE_INFO_FG); }
                default -> { setBackground(UIConstants.BADGE_GREY_BG); setForeground(UIConstants.BADGE_GREY_FG); }
            }
            return this;
        }
    }
}
