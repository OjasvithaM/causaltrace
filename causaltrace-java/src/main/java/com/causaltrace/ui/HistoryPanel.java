package com.causaltrace.ui;

import com.causaltrace.controller.InvestigationController;
import com.causaltrace.model.SimulationChange;
import com.causaltrace.model.SimulationRun;
import com.causaltrace.visualization.ThemePalette;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.util.List;

/**
 * Experiment History module listing all persisted simulation runs, showing modifications,
 * comparing two selected runs side-by-side, reopening into investigation context, and deleting.
 */
public class HistoryPanel extends JPanel {

    private final InvestigationController controller;
    private final DefaultTableModel model = new DefaultTableModel(
            new Object[]{"Run ID", "Investigation", "Experiment Name", "Timestamp", "Changes", "Modified Outcome"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);
    private final JTextArea txtDetails = new JTextArea(9, 40);
    private List<SimulationRun> runs = List.of();

    public HistoryPanel(InvestigationController controller) {
        this.controller = controller;
        setLayout(new BorderLayout(12, 12));
        setBackground(ThemePalette.bgCanvas());
        setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        add(ThemePalette.titleLabel("Counterfactual Experiment History"), BorderLayout.NORTH);

        JPanel center = new JPanel(new BorderLayout(10, 10));
        center.setOpaque(false);

        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        toolbar.setOpaque(false);
        JButton btnRefresh = ThemePalette.secondaryButton("Refresh");
        btnRefresh.addActionListener(e -> refreshHistory());
        JButton btnCompareTwo = ThemePalette.primaryButton("Compare Two Selected Runs");
        btnCompareTwo.addActionListener(e -> compareSelectedRuns());
        JButton btnReopen = ThemePalette.secondaryButton("Reopen Investigation in Lab");
        btnReopen.addActionListener(e -> reopenSelected());
        JButton btnDelete = ThemePalette.secondaryButton("Delete Run");
        btnDelete.addActionListener(e -> deleteSelected());
        toolbar.add(btnRefresh);
        toolbar.add(btnCompareTwo);
        toolbar.add(btnReopen);
        toolbar.add(btnDelete);

        ThemePalette.styleTable(table);
        table.getSelectionModel().addListSelectionListener(e -> {
            int row = table.getSelectedRow();
            if (!e.getValueIsAdjusting() && row >= 0 && row < runs.size()) {
                showRunDetails(runs.get(row));
            }
        });

        center.add(toolbar, BorderLayout.NORTH);
        center.add(new JScrollPane(table), BorderLayout.CENTER);
        add(center, BorderLayout.CENTER);

        txtDetails.setEditable(false);
        txtDetails.setFont(ThemePalette.fontMono());
        JScrollPane detailScroll = new JScrollPane(txtDetails);
        detailScroll.setPreferredSize(new Dimension(760, 190));
        add(detailScroll, BorderLayout.SOUTH);

        refreshHistory();
    }

    public void refreshHistory() {
        runs = controller.getService().listAllSimulationRuns();
        model.setRowCount(0);
        for (SimulationRun r : runs) {
            model.addRow(new Object[]{
                    r.getId(), r.getInvestigationId(), r.getName(),
                    r.getCreatedAt().toString(), r.getChanges().size(), r.getModifiedOutcomeSummary()
            });
        }
    }

    private void showRunDetails(SimulationRun run) {
        StringBuilder sb = new StringBuilder();
        sb.append("Simulation Run: ").append(run.getId()).append(" — ").append(run.getName()).append("\n");
        sb.append("Original Outcome : ").append(run.getOriginalOutcomeSummary()).append("\n");
        sb.append("Modified Outcome : ").append(run.getModifiedOutcomeSummary()).append("\n");
        sb.append("Modifications Applied (").append(run.getChanges().size()).append("):\n");
        for (SimulationChange ch : run.getChanges()) {
            sb.append("  - ").append(ch.getSummary()).append("\n");
        }
        txtDetails.setText(sb.toString());
    }

    private void compareSelectedRuns() {
        int[] selected = table.getSelectedRows();
        if (selected.length != 2) {
            JOptionPane.showMessageDialog(this, "Hold Ctrl/Cmd and select exactly 2 simulation runs to compare.", "Select Two Runs", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        SimulationRun r1 = runs.get(selected[0]);
        SimulationRun r2 = runs.get(selected[1]);
        txtDetails.setText(
                "SIDE-BY-SIDE SIMULATION RUN COMPARISON\n"
                        + "=====================================\n"
                        + "Run A: " + r1.getId() + " (" + r1.getName() + ")\n"
                        + "  Modified Outcome: " + r1.getModifiedOutcomeSummary() + " | Changes: " + r1.getChanges().size() + "\n\n"
                        + "Run B: " + r2.getId() + " (" + r2.getName() + ")\n"
                        + "  Modified Outcome: " + r2.getModifiedOutcomeSummary() + " | Changes: " + r2.getChanges().size()
        );
    }

    private void reopenSelected() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= runs.size()) return;
        String invId = runs.get(row).getInvestigationId();
        controller.getService().findInvestigation(invId).ifPresent(inv -> {
            controller.setActiveInvestigation(inv);
            controller.navigateTo("COUNTERFACTUAL");
        });
    }

    private void deleteSelected() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= runs.size()) return;
        SimulationRun target = runs.get(row);
        int confirm = JOptionPane.showConfirmDialog(this, "Delete simulation run '" + target.getName() + "'?",
                "Confirm Delete", JOptionPane.YES_NO_OPTION);
        if (confirm == JOptionPane.YES_OPTION) {
            controller.getService().deleteSimulationRun(target.getId());
            txtDetails.setText("");
            refreshHistory();
        }
    }
}
