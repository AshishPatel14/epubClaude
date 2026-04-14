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
import java.util.Timer;
import java.util.TimerTask;

/**
 * Queue manager — live job table with badge status, progress bars, and controls.
 */
public class QueueManagerPanel extends JPanel {

    private final MainFrame mainFrame;
    private final ConversionQueueManager queueManager;

    private DefaultTableModel tableModel;
    private JTable jobTable;
    private JLabel queueInfoLabel;
    private Timer refreshTimer;

    private static final String[] COLS = {
        "Job ID", "File", "Output Format", "Status", "Progress", "Started", "Output Path"
    };

    public QueueManagerPanel(MainFrame mainFrame, ConversionQueueManager queueManager) {
        this.mainFrame    = mainFrame;
        this.queueManager = queueManager;
        setLayout(new BorderLayout());
        setBackground(UIConstants.CONTENT_BG);
        buildUI();
        startRefreshTimer();
        registerCallbacks();
    }

    // ─── Build ────────────────────────────────────────────────────────────────

    private void buildUI() {
        add(UIConstants.panelHeader("Queue Manager",
                "Monitor and control active conversion jobs"), BorderLayout.NORTH);
        add(buildControls(), BorderLayout.SOUTH);

        JPanel center = new JPanel(new BorderLayout(0, 0));
        center.setBackground(UIConstants.CONTENT_BG);
        center.setBorder(BorderFactory.createEmptyBorder(16, 24, 0, 24));
        center.add(buildTableCard(), BorderLayout.CENTER);
        add(center, BorderLayout.CENTER);
    }

    private JPanel buildControls() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(UIConstants.CONTENT_BG);
        bar.setBorder(BorderFactory.createEmptyBorder(10, 24, 16, 24));

        queueInfoLabel = new JLabel("Queue: 0 pending  |  0 active");
        queueInfoLabel.setFont(UIConstants.FONT_BODY);
        queueInfoLabel.setForeground(UIConstants.TEXT_SECONDARY);
        bar.add(queueInfoLabel, BorderLayout.WEST);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btns.setOpaque(false);

        JButton retryBtn = UIConstants.outlineButton("Retry Failed");
        retryBtn.addActionListener(e -> retryAllFailed());

        JButton pauseBtn = UIConstants.outlineButton("Pause All");
        pauseBtn.addActionListener(e -> { queueManager.pause(); mainFrame.setStatus("Queue paused"); });

        JButton resumeBtn = UIConstants.successButton("Resume");
        resumeBtn.addActionListener(e -> { queueManager.resume(); mainFrame.setStatus("Queue resumed"); });

        JButton cancelBtn = UIConstants.dangerButton("Cancel All");
        cancelBtn.addActionListener(e -> {
            if (JOptionPane.showConfirmDialog(this, "Cancel all active jobs?",
                    "Confirm Cancel", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION)
                queueManager.cancelAll();
        });

        btns.add(retryBtn);
        btns.add(pauseBtn);
        btns.add(resumeBtn);
        btns.add(cancelBtn);
        bar.add(btns, BorderLayout.EAST);
        return bar;
    }

    private JPanel buildTableCard() {
        JPanel card = new JPanel(new BorderLayout());
        card.setBackground(UIConstants.CARD_BG);
        card.setBorder(new UIConstants.RoundedLineBorder(UIConstants.CARD_BORDER, UIConstants.CARD_ARC));

        tableModel = new DefaultTableModel(COLS, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
            @Override public Class<?> getColumnClass(int c) {
                return c == 4 ? Integer.class : String.class;
            }
        };

        jobTable = new JTable(tableModel);
        UIConstants.styleTable(jobTable);

        // Column widths
        int[] widths = {70, 290, 110, 155, 90, 80, 280};
        for (int i = 0; i < widths.length; i++)
            jobTable.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);

        // Status badge renderer (col 3)
        jobTable.getColumnModel().getColumn(3).setCellRenderer(new StatusBadgeRenderer());

        // Progress bar renderer (col 4)
        jobTable.getColumnModel().getColumn(4).setCellRenderer(new ProgressBarRenderer());

        // Right-click popup
        JPopupMenu popup = new JPopupMenu();
        popup.add(menuItem("Cancel Job",           e -> cancelSelectedJob()));
        popup.add(menuItem("Retry Job",            e -> retrySelectedJob()));
        popup.addSeparator();
        popup.add(menuItem("Open Output Location", e -> openOutputLocation()));
        jobTable.setComponentPopupMenu(popup);

        JScrollPane sp = new JScrollPane(jobTable);
        sp.setBorder(null);
        sp.getViewport().setBackground(UIConstants.CARD_BG);
        card.add(sp, BorderLayout.CENTER);
        return card;
    }

    private JMenuItem menuItem(String text, java.awt.event.ActionListener action) {
        JMenuItem item = new JMenuItem(text);
        item.setFont(UIConstants.FONT_BODY);
        item.addActionListener(action);
        return item;
    }

    // ─── Refresh ──────────────────────────────────────────────────────────────

    private void refreshTable() {
        List<ConversionJob> jobs = queueManager.getAllJobs();
        SwingUtilities.invokeLater(() -> {
            tableModel.setRowCount(0);
            for (ConversionJob job : jobs) {
                String file    = job.getInputFile()    != null ? job.getInputFile().getFileName().toString() : "?";
                String fmt     = job.getOutputFormat() != null ? job.getOutputFormat().getDisplayName() : "?";
                String status  = job.getStatus()       != null ? job.getStatus().getDisplayName() : "?";
                String started = job.getStartedAt()    != null ? job.getStartedAt().toString().substring(11, 19) : "--";
                String output  = job.getOutputFilePath() != null ? job.getOutputFilePath() : "--";
                tableModel.addRow(new Object[]{
                    job.getJobId().substring(0, 8),
                    file, fmt, status,
                    job.getProgressPercent(),
                    started, output
                });
            }
            queueInfoLabel.setText(String.format(
                "Queue: %d pending  |  %d active  |  %d total",
                queueManager.getQueueSize(),
                queueManager.getActiveJobs().size(),
                jobs.size()
            ));
        });
    }

    private void startRefreshTimer() {
        refreshTimer = new Timer(true);
        refreshTimer.scheduleAtFixedRate(new TimerTask() {
            @Override public void run() { refreshTable(); }
        }, 0, 1000);
    }

    private void registerCallbacks() {
        queueManager.setOnJobCompleted(job -> refreshTable());
        queueManager.setOnJobFailed(job -> refreshTable());
    }

    // ─── Actions ──────────────────────────────────────────────────────────────

    private void cancelSelectedJob() {
        int row = jobTable.getSelectedRow();
        if (row < 0) return;
        String id = (String) tableModel.getValueAt(row, 0);
        queueManager.getAllJobs().stream()
                .filter(j -> j.getJobId().startsWith(id))
                .findFirst()
                .ifPresent(j -> queueManager.cancelJob(j.getJobId()));
    }

    private void retrySelectedJob() {
        int row = jobTable.getSelectedRow();
        if (row < 0) return;
        String id = (String) tableModel.getValueAt(row, 0);
        queueManager.getAllJobs().stream()
                .filter(j -> j.getJobId().startsWith(id))
                .findFirst()
                .ifPresent(j -> queueManager.retryJob(j.getJobId()));
    }

    private void retryAllFailed() {
        queueManager.getAllJobs().stream()
                .filter(j -> j.getStatus() == ConversionStatus.FAILED)
                .forEach(j -> queueManager.retryJob(j.getJobId()));
    }

    private void openOutputLocation() {
        int row = jobTable.getSelectedRow();
        if (row < 0) return;
        String path = (String) tableModel.getValueAt(row, 6);
        if ("--".equals(path)) return;
        try { Desktop.getDesktop().open(new java.io.File(path).getParentFile()); }
        catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Could not open: " + e.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    // ─── Renderers ────────────────────────────────────────────────────────────

    private static class StatusBadgeRenderer extends JLabel implements TableCellRenderer {
        StatusBadgeRenderer() {
            setOpaque(true);
            setHorizontalAlignment(CENTER);
            setFont(UIConstants.FONT_SMALL);
            setBorder(BorderFactory.createEmptyBorder(3, 10, 3, 10));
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
                case "Cancelled"               -> { setBackground(UIConstants.BADGE_GREY_BG); setForeground(UIConstants.BADGE_GREY_FG); }
                case "Converting", "Parsing"   -> { setBackground(UIConstants.BADGE_INFO_BG); setForeground(UIConstants.BADGE_INFO_FG); }
                default -> { setBackground(UIConstants.BADGE_GREY_BG); setForeground(UIConstants.BADGE_GREY_FG); }
            }
            return this;
        }
    }

    private static class ProgressBarRenderer extends JProgressBar implements TableCellRenderer {
        ProgressBarRenderer() {
            setMinimum(0); setMaximum(100);
            setStringPainted(true);
            setBorderPainted(false);
            setForeground(UIConstants.CLR_BLUE);
            setBackground(new Color(226, 232, 240));
            setFont(UIConstants.FONT_SMALL);
        }
        @Override
        public Component getTableCellRendererComponent(JTable t, Object val,
                boolean sel, boolean focus, int row, int col) {
            int v = val instanceof Integer ? (Integer) val : 0;
            setValue(v);
            setString(v + "%");
            return this;
        }
    }
}
