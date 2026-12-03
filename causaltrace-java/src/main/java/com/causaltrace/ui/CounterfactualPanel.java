package com.causaltrace.ui;

import com.causaltrace.controller.InvestigationController;
import com.causaltrace.model.Dependency;
import com.causaltrace.model.Event;
import com.causaltrace.model.Finding;
import com.causaltrace.model.Investigation;
import com.causaltrace.model.Severity;
import com.causaltrace.simulation.ComparisonReport;
import com.causaltrace.simulation.CounterfactualScenario;
import com.causaltrace.simulation.CounterfactualSimulationEngine;
import com.causaltrace.visualization.ComparisonPanel;
import com.causaltrace.visualization.ThemePalette;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.time.Instant;
import java.util.List;

/**
 * Counterfactual Replay Lab: allows creating an isolated scenario copy,
 * applying perturbations (remove event, shift timestamp, change severity, break dependency,
 * recover component state), running simulation in a background SwingWorker,
 * stepping through replay frames, and saving experiment runs to SQLite.
 */
public class CounterfactualPanel extends JPanel {

    private final InvestigationController controller;
    private final JComboBox<String> cmbEvent = new JComboBox<>();
    private final JComboBox<Severity> cmbNewSeverity = new JComboBox<>(Severity.values());
    private final JComboBox<String> cmbDependency = new JComboBox<>();
    private final JComboBox<String> cmbComponent = new JComboBox<>();
    private final JComboBox<String> cmbComponentState = new JComboBox<>(new String[]{"NOMINAL", "DEGRADED", "FAILED", "PENDING"});
    private final JTextField txtShiftSeconds = new JTextField("-10", 5);
    private final JTextField txtRunName = new JTextField("Counterfactual Experiment #1", 20);
    private final JTextArea txtOriginal = new JTextArea(10, 32);
    private final JTextArea txtModified = new JTextArea(10, 32);
    private final JTextArea txtComparison = new JTextArea(6, 40);
    private final JLabel lblReplayStep = new JLabel("Replay Step: 0 / 0");
    private final ComparisonPanel comparisonPanel = new ComparisonPanel();

    private CounterfactualScenario activeScenario;
    private ComparisonReport latestReport;
    private int replayCursor = 0;

    public CounterfactualPanel(InvestigationController controller) {
        this.controller = controller;
        setLayout(new BorderLayout(12, 12));
        setBackground(ThemePalette.bgCanvas());
        setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));

        add(buildHeaderAndControls(), BorderLayout.NORTH);
        add(buildSplitComparison(), BorderLayout.CENTER);
        add(buildBottomStepper(), BorderLayout.SOUTH);

        controller.addActiveInvestigationListener(inv -> resetScenario());
        resetScenario();
    }

    private JPanel buildHeaderAndControls() {
        JPanel top = new JPanel(new BorderLayout(8, 8));
        top.setOpaque(false);
        top.add(ThemePalette.titleLabel("Counterfactual Replay Lab — Controlled What-If Simulation"), BorderLayout.NORTH);

        JPanel controls = new JPanel(new GridLayout(2, 1, 6, 6));
        controls.setOpaque(false);

        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        row1.setOpaque(false);
        row1.add(new JLabel("Event:") {{ setForeground(ThemePalette.textMuted()); }});
        row1.add(cmbEvent);
        JButton btnRemoveEvt = ThemePalette.secondaryButton("Remove Event");
        btnRemoveEvt.addActionListener(e -> applyRemoveEvent());
        row1.add(btnRemoveEvt);

        row1.add(new JLabel("Shift (s):") {{ setForeground(ThemePalette.textMuted()); }});
        row1.add(txtShiftSeconds);
        JButton btnShift = ThemePalette.secondaryButton("Shift Timestamp");
        btnShift.addActionListener(e -> applyShiftTimestamp());
        row1.add(btnShift);

        row1.add(cmbNewSeverity);
        JButton btnSev = ThemePalette.secondaryButton("Set Severity");
        btnSev.addActionListener(e -> applySeverityChange());
        row1.add(btnSev);

        JPanel row2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        row2.setOpaque(false);
        row2.add(new JLabel("Dependency:") {{ setForeground(ThemePalette.textMuted()); }});
        row2.add(cmbDependency);
        JButton btnRemDep = ThemePalette.secondaryButton("Break Dependency");
        btnRemDep.addActionListener(e -> applyRemoveDependency());
        row2.add(btnRemDep);

        row2.add(new JLabel("Component:") {{ setForeground(ThemePalette.textMuted()); }});
        row2.add(cmbComponent);
        row2.add(cmbComponentState);
        JButton btnCompState = ThemePalette.secondaryButton("Set Component State");
        btnCompState.addActionListener(e -> applyComponentState());
        row2.add(btnCompState);

        JButton btnRun = ThemePalette.primaryButton("Run & Save Simulation");
        btnRun.addActionListener(e -> runSimulationAsync(true));
        JButton btnPreview = ThemePalette.secondaryButton("Preview Diff");
        btnPreview.addActionListener(e -> runSimulationAsync(false));
        JButton btnReset = ThemePalette.secondaryButton("Reset Scenario");
        btnReset.addActionListener(e -> resetScenario());

        row2.add(txtRunName);
        row2.add(btnPreview);
        row2.add(btnRun);
        row2.add(btnReset);

        controls.add(row1);
        controls.add(row2);
        top.add(controls, BorderLayout.CENTER);
        return top;
    }

    private JPanel buildSplitComparison() {
        JPanel center = new JPanel(new BorderLayout(10, 10));
        center.setOpaque(false);
        center.add(comparisonPanel, BorderLayout.NORTH);

        txtOriginal.setEditable(false);
        txtModified.setEditable(false);
        txtOriginal.setFont(ThemePalette.fontMono());
        txtModified.setFont(ThemePalette.fontMono());

        JPanel origCard = ThemePalette.createCardPanel();
        origCard.setLayout(new BorderLayout(6, 6));
        JLabel l1 = new JLabel("ORIGINAL SCENARIO (Immutable Baseline)");
        l1.setForeground(ThemePalette.accentBlue());
        origCard.add(l1, BorderLayout.NORTH);
        origCard.add(new JScrollPane(txtOriginal), BorderLayout.CENTER);

        JPanel modCard = ThemePalette.createCardPanel();
        modCard.setLayout(new BorderLayout(6, 6));
        JLabel l2 = new JLabel("MODIFIED COUNTERFACTUAL SCENARIO");
        l2.setForeground(ThemePalette.accentCyan());
        modCard.add(l2, BorderLayout.NORTH);
        modCard.add(new JScrollPane(txtModified), BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, origCard, modCard);
        split.setResizeWeight(0.5);
        split.setOpaque(false);
        center.add(split, BorderLayout.CENTER);
        return center;
    }

    private JPanel buildBottomStepper() {
        JPanel bottom = new JPanel(new BorderLayout(8, 8));
        bottom.setOpaque(false);

        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        bar.setOpaque(false);
        JButton btnPrev = ThemePalette.secondaryButton("< Prev Step");
        btnPrev.addActionListener(e -> stepReplay(-1));
        JButton btnNext = ThemePalette.secondaryButton("Next Step >");
        btnNext.addActionListener(e -> stepReplay(1));
        lblReplayStep.setForeground(ThemePalette.textPrimary());
        lblReplayStep.setFont(ThemePalette.fontMono());
        bar.add(btnPrev);
        bar.add(btnNext);
        bar.add(lblReplayStep);

        txtComparison.setEditable(false);
        txtComparison.setFont(ThemePalette.fontMono());
        bottom.add(bar, BorderLayout.NORTH);
        bottom.add(new JScrollPane(txtComparison), BorderLayout.CENTER);
        return bottom;
    }

    public void resetScenario() {
        Investigation inv = controller.getActiveInvestigation();
        if (inv == null) {
            activeScenario = null;
            return;
        }
        List<Event> origEvents = controller.getService().listEvents(inv.getId());
        List<Dependency> origDeps = controller.getService().listDependencies(inv.getId());
        activeScenario = controller.getService().getSimulationEngine().createScenario(inv.getId(), origEvents, origDeps);
        refreshCombos();
        runSimulationAsync(false);
    }

    private void refreshCombos() {
        cmbEvent.removeAllItems();
        cmbDependency.removeAllItems();
        cmbComponent.removeAllItems();
        if (activeScenario == null) return;
        for (Event e : activeScenario.getEvents()) {
            cmbEvent.addItem(e.getId());
            boolean exists = false;
            for (int i = 0; i < cmbComponent.getItemCount(); i++) {
                if (cmbComponent.getItemAt(i).equals(e.getSourceComponent())) exists = true;
            }
            if (!exists) cmbComponent.addItem(e.getSourceComponent());
        }
        for (Dependency d : activeScenario.getDependencies()) {
            cmbDependency.addItem(d.getId() + " (" + d.getSourceEventId() + "->" + d.getTargetEventId() + ")");
        }
    }

    private void applyRemoveEvent() {
        if (activeScenario == null || cmbEvent.getSelectedItem() == null) return;
        controller.getService().getSimulationEngine().removeEvent(activeScenario, (String) cmbEvent.getSelectedItem());
        refreshCombos();
        runSimulationAsync(false);
    }

    private void applyShiftTimestamp() {
        if (activeScenario == null || cmbEvent.getSelectedItem() == null) return;
        try {
            long sec = Long.parseLong(txtShiftSeconds.getText().trim());
            String id = (String) cmbEvent.getSelectedItem();
            Instant old = activeScenario.getEvents().stream().filter(e -> e.getId().equals(id)).findFirst().orElseThrow().getTimestamp();
            controller.getService().getSimulationEngine().changeEventTimestamp(activeScenario, id, old.plusSeconds(sec));
            runSimulationAsync(false);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Enter an integer offset in seconds.", "Input Error", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void applySeverityChange() {
        if (activeScenario == null || cmbEvent.getSelectedItem() == null) return;
        controller.getService().getSimulationEngine().changeEventSeverity(
                activeScenario, (String) cmbEvent.getSelectedItem(), (Severity) cmbNewSeverity.getSelectedItem());
        runSimulationAsync(false);
    }

    private void applyRemoveDependency() {
        if (activeScenario == null || cmbDependency.getSelectedItem() == null) return;
        String raw = (String) cmbDependency.getSelectedItem();
        String depId = raw.split(" ")[0];
        controller.getService().getSimulationEngine().removeDependency(activeScenario, depId);
        refreshCombos();
        runSimulationAsync(false);
    }

    private void applyComponentState() {
        if (activeScenario == null || cmbComponent.getSelectedItem() == null) return;
        controller.getService().getSimulationEngine().changeComponentState(
                activeScenario, (String) cmbComponent.getSelectedItem(), (String) cmbComponentState.getSelectedItem());
        runSimulationAsync(false);
    }

    private void runSimulationAsync(boolean persistRun) {
        Investigation inv = controller.getActiveInvestigation();
        if (inv == null || activeScenario == null) return;

        controller.setBusy(true, "Executing counterfactual simulation...");
        new SwingWorker<ComparisonReport, Void>() {
            @Override
            protected ComparisonReport doInBackground() {
                List<Event> origEvents = controller.getService().listEvents(inv.getId());
                List<Dependency> origDeps = controller.getService().listDependencies(inv.getId());
                CounterfactualSimulationEngine engine = controller.getService().getSimulationEngine();
                ComparisonReport report = engine.runComparison(inv.getId(), origEvents, origDeps, activeScenario, null);
                if (persistRun) {
                    String name = txtRunName.getText().isBlank() ? "Counterfactual Run" : txtRunName.getText().trim();
                    controller.getService().runAndPersistCounterfactual(inv.getId(), name, "User-defined counterfactual", activeScenario, null);
                }
                return report;
            }

            @Override
            protected void done() {
                try {
                    latestReport = get();
                    comparisonPanel.setReport(latestReport);
                    renderReport(latestReport);
                    controller.setBusy(false, persistRun ? "Simulation saved to Experiment History." : "Counterfactual diff updated.");
                } catch (Exception ex) {
                    controller.setBusy(false, "Simulation failed: " + ex.getMessage());
                }
            }
        }.execute();
    }

    private void renderReport(ComparisonReport report) {
        StringBuilder o = new StringBuilder();
        o.append("Outcome: ").append(report.getOriginalOutcomeSummary()).append("\n\nFindings:\n");
        for (Finding f : report.getOriginalFindings()) {
            o.append("- [").append(f.getRuleCode()).append("] ").append(f.getTitle()).append("\n");
        }
        txtOriginal.setText(o.toString());

        StringBuilder m = new StringBuilder();
        m.append("Outcome: ").append(report.getModifiedOutcomeSummary()).append("\n\nApplied Changes:\n");
        report.getChanges().forEach(c -> m.append("* ").append(c.getSummary()).append("\n"));
        m.append("\nUpdated Findings:\n");
        for (Finding f : report.getModifiedFindings()) {
            m.append("- [").append(f.getRuleCode()).append("] ").append(f.getTitle()).append("\n");
        }
        txtModified.setText(m.toString());

        replayCursor = 0;
        renderReplayStep();
    }

    private void stepReplay(int delta) {
        if (latestReport == null || latestReport.getReplaySteps().isEmpty()) return;
        replayCursor = Math.max(0, Math.min(latestReport.getReplaySteps().size() - 1, replayCursor + delta));
        renderReplayStep();
    }

    private void renderReplayStep() {
        if (latestReport == null || latestReport.getReplaySteps().isEmpty()) return;
        List<ComparisonReport.ReplayStep> steps = latestReport.getReplaySteps();
        ComparisonReport.ReplayStep step = steps.get(replayCursor);
        lblReplayStep.setText("Replay Step: " + (replayCursor + 1) + " / " + steps.size());

        StringBuilder sb = new StringBuilder();
        sb.append("[").append(step.status()).append("] ").append(step.phase()).append(": ").append(step.description()).append("\n");
        sb.append("Resolved Hypotheses: ").append(latestReport.getResolvedFindings().size())
          .append(" | Newly Introduced Hypotheses: ").append(latestReport.getNewFindings().size()).append("\n");
        for (Finding rf : latestReport.getResolvedFindings()) {
            sb.append("  RESOLVED -> ").append(rf.getTitle()).append("\n");
        }
        for (Finding nf : latestReport.getNewFindings()) {
            sb.append("  NEW -> ").append(nf.getTitle()).append("\n");
        }
        txtComparison.setText(sb.toString());
    }
}
