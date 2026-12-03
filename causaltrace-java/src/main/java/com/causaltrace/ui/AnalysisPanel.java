package com.causaltrace.ui;

import com.causaltrace.controller.InvestigationController;
import com.causaltrace.engine.DependencyAnalysisEngine;
import com.causaltrace.model.Dependency;
import com.causaltrace.model.DependencyType;
import com.causaltrace.model.Event;
import com.causaltrace.model.Finding;
import com.causaltrace.model.Investigation;
import com.causaltrace.visualization.CausalTreePanel;
import com.causaltrace.visualization.DependencyGraphPanel;
import com.causaltrace.visualization.ThemePalette;
import com.causaltrace.visualization.TimelinePanel;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.util.List;
import java.util.UUID;

/**
 * Unified Investigation Analysis workspace integrating:
 * 1. Interactive Chronological Timeline
 * 2. Causal Tree Visualizer (with manual add/remove relationship & acyclicity check)
 * 3. Dependency Graph Explorer (DFS, BFS, Cycle Detection, Topological Sort)
 * 4. Explainable Root Cause Analysis Hypotheses
 */
public class AnalysisPanel extends JPanel {

    private final InvestigationController controller;
    private final JTabbedPane tabs = new JTabbedPane();
    private final TimelinePanel timelinePanel = new TimelinePanel();
    private final CausalTreePanel causalTreePanel = new CausalTreePanel();
    private final DependencyGraphPanel graphPanel = new DependencyGraphPanel();

    private final JTextArea txtInspector = new JTextArea(6, 32);
    private final JTextArea txtGraphAlgoOutput = new JTextArea(7, 36);
    private final JComboBox<String> cmbFocalEvent = new JComboBox<>();
    private final JComboBox<String> cmbSourceEvent = new JComboBox<>();
    private final JComboBox<String> cmbTargetEvent = new JComboBox<>();
    private final JComboBox<DependencyType> cmbDepType = new JComboBox<>(DependencyType.values());
    private final JCheckBox chkConfirmed = new JCheckBox("Confirmed Relationship", true);

    private final DefaultTableModel rcaModel = new DefaultTableModel(
            new Object[]{"Rule", "Hypothesis Title", "Confidence", "Priority", "Related Events"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable rcaTable = new JTable(rcaModel);
    private final JTextArea txtRcaDetail = new JTextArea(7, 36);

    private List<Event> currentEvents = List.of();
    private List<Dependency> currentDeps = List.of();
    private List<Finding> currentFindings = List.of();
    private DependencyAnalysisEngine.GraphSummary currentSummary;

    public AnalysisPanel(InvestigationController controller) {
        this.controller = controller;
        setLayout(new BorderLayout(12, 12));
        setBackground(ThemePalette.bgCanvas());
        setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));

        add(ThemePalette.titleLabel("Investigation Analysis: Timeline, Causal Tree, Dependency Graph & Root Cause Hypotheses"), BorderLayout.NORTH);

        txtInspector.setEditable(false);
        txtInspector.setLineWrap(true);
        txtInspector.setWrapStyleWord(true);
        txtInspector.setFont(ThemePalette.fontMono());

        tabs.addTab("Timeline", buildTimelineTab());
        tabs.addTab("Causal Tree", buildCausalTreeTab());
        tabs.addTab("Dependency Graph", buildGraphTab());
        tabs.addTab("Root Cause Analysis", buildRcaTab());
        add(tabs, BorderLayout.CENTER);

        timelinePanel.setOnEventSelected(ev -> showEventDetails(ev));
        causalTreePanel.setOnNodeSelected(ev -> showEventDetails(ev));
        graphPanel.setOnNodeSelected(id -> currentEvents.stream().filter(e -> e.getId().equals(id)).findFirst().ifPresent(this::showEventDetails));

        controller.addActiveInvestigationListener(inv -> refreshAnalysis());
        refreshAnalysis();
    }

    public void selectTab(int index) {
        if (index >= 0 && index < tabs.getTabCount()) {
            tabs.setSelectedIndex(index);
        }
    }

    private JPanel buildTimelineTab() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBackground(ThemePalette.bgCanvas());

        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        bar.setOpaque(false);
        JButton btnZoomIn = ThemePalette.secondaryButton("Zoom In");
        btnZoomIn.addActionListener(e -> timelinePanel.setZoomFactor(1.6));
        JButton btnReset = ThemePalette.secondaryButton("Reset View");
        btnReset.addActionListener(e -> timelinePanel.resetView());
        bar.add(btnZoomIn);
        bar.add(btnReset);

        panel.add(bar, BorderLayout.NORTH);
        panel.add(timelinePanel, BorderLayout.CENTER);
        panel.add(new JScrollPane(txtInspector), BorderLayout.SOUTH);
        return panel;
    }

    private JPanel buildCausalTreeTab() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBackground(ThemePalette.bgCanvas());

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        controls.setOpaque(false);
        controls.add(new JLabel("Focal Outcome:") {{ setForeground(ThemePalette.textMuted()); }});
        controls.add(cmbFocalEvent);
        JButton btnRebuild = ThemePalette.secondaryButton("Build Causal Tree");
        btnRebuild.addActionListener(e -> causalTreePanel.setTreeData(currentEvents, currentDeps, (String) cmbFocalEvent.getSelectedItem()));
        controls.add(btnRebuild);

        controls.add(new JLabel("Add Edge:") {{ setForeground(ThemePalette.textMuted()); }});
        controls.add(cmbSourceEvent);
        controls.add(new JLabel("->") {{ setForeground(ThemePalette.textMuted()); }});
        controls.add(cmbTargetEvent);
        controls.add(cmbDepType);
        chkConfirmed.setOpaque(false);
        chkConfirmed.setForeground(ThemePalette.textPrimary());
        controls.add(chkConfirmed);

        JButton btnAddEdge = ThemePalette.primaryButton("Add Relationship");
        btnAddEdge.addActionListener(e -> addRelationship(true));
        controls.add(btnAddEdge);

        panel.add(controls, BorderLayout.NORTH);
        panel.add(causalTreePanel, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildGraphTab() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBackground(ThemePalette.bgCanvas());

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        controls.setOpaque(false);

        JButton btnDfs = ThemePalette.secondaryButton("Run DFS");
        btnDfs.addActionListener(e -> runGraphTraversal(true));
        JButton btnBfs = ThemePalette.secondaryButton("Run BFS");
        btnBfs.addActionListener(e -> runGraphTraversal(false));
        JButton btnCycles = ThemePalette.secondaryButton("Detect Cycles");
        btnCycles.addActionListener(e -> showCycleAndTopoSummary());
        JButton btnPath = ThemePalette.secondaryButton("Shortest Path");
        btnPath.addActionListener(e -> showShortestPath());
        JButton btnReset = ThemePalette.secondaryButton("Reset Graph");
        btnReset.addActionListener(e -> graphPanel.resetView());

        controls.add(new JLabel("From/To:") {{ setForeground(ThemePalette.textMuted()); }});
        controls.add(cmbSourceEvent);
        controls.add(cmbTargetEvent);
        controls.add(btnDfs);
        controls.add(btnBfs);
        controls.add(btnPath);
        controls.add(btnCycles);
        controls.add(btnReset);

        txtGraphAlgoOutput.setEditable(false);
        txtGraphAlgoOutput.setFont(ThemePalette.fontMono());

        panel.add(controls, BorderLayout.NORTH);
        panel.add(graphPanel, BorderLayout.CENTER);
        panel.add(new JScrollPane(txtGraphAlgoOutput), BorderLayout.SOUTH);
        return panel;
    }

    private JPanel buildRcaTab() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBackground(ThemePalette.bgCanvas());

        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        bar.setOpaque(false);
        JButton btnRunRca = ThemePalette.primaryButton("Re-Evaluate Rule-Based Hypotheses");
        btnRunRca.addActionListener(e -> runBackgroundRca());
        bar.add(btnRunRca);
        JLabel note = new JLabel("All findings are transparent rule-based hypotheses. Temporal order alone does not prove causation.");
        note.setForeground(ThemePalette.textMuted());
        bar.add(note);

        ThemePalette.styleTable(rcaTable);
        rcaTable.getSelectionModel().addListSelectionListener(e -> {
            int row = rcaTable.getSelectedRow();
            if (!e.getValueIsAdjusting() && row >= 0 && row < currentFindings.size()) {
                Finding f = currentFindings.get(row);
                txtRcaDetail.setText(
                        "Title: " + f.getTitle() + "\n"
                                + "Classification: " + f.getHypothesisLabel() + "\n"
                                + "Rule Code: " + f.getRuleCode() + " | Priority: " + f.getPriorityLevel()
                                + " | Confidence: " + Math.round(f.getConfidenceScore() * 100) + "%\n"
                                + "Related Events: " + String.join(", ", f.getRelatedEventIds()) + "\n"
                                + "Evidence Used: " + f.getEvidenceUsed() + "\n"
                                + "Reason Flagged: " + f.getReasonForFlagging() + "\n"
                                + "Suggested Next Step: " + f.getNextStep()
                );
            }
        });

        txtRcaDetail.setEditable(false);
        txtRcaDetail.setLineWrap(true);
        txtRcaDetail.setWrapStyleWord(true);
        txtRcaDetail.setFont(ThemePalette.fontMono());

        panel.add(bar, BorderLayout.NORTH);
        panel.add(new JScrollPane(rcaTable), BorderLayout.CENTER);
        JScrollPane detailScroll = new JScrollPane(txtRcaDetail);
        detailScroll.setPreferredSize(new Dimension(720, 160));
        panel.add(detailScroll, BorderLayout.SOUTH);
        return panel;
    }

    public void refreshAnalysis() {
        Investigation inv = controller.getActiveInvestigation();
        if (inv == null) {
            timelinePanel.setEvents(List.of());
            causalTreePanel.setTreeData(List.of(), List.of(), null);
            return;
        }
        currentEvents = controller.getService().listEvents(inv.getId());
        currentDeps = controller.getService().listDependencies(inv.getId());
        currentFindings = controller.getService().listFindings(inv.getId());
        currentSummary = controller.getService().getDependencyEngine().analyze(currentEvents, currentDeps);

        cmbFocalEvent.removeAllItems();
        cmbSourceEvent.removeAllItems();
        cmbTargetEvent.removeAllItems();
        for (Event e : currentEvents) {
            cmbFocalEvent.addItem(e.getId());
            cmbSourceEvent.addItem(e.getId());
            cmbTargetEvent.addItem(e.getId());
        }
        if (!currentEvents.isEmpty()) {
            cmbFocalEvent.setSelectedIndex(currentEvents.size() - 1);
            cmbSourceEvent.setSelectedIndex(0);
            cmbTargetEvent.setSelectedIndex(currentEvents.size() - 1);
        }

        timelinePanel.setEvents(currentEvents);
        causalTreePanel.setTreeData(currentEvents, currentDeps, (String) cmbFocalEvent.getSelectedItem());
        graphPanel.setGraphData(currentSummary.graph(), currentSummary.suspiciousEdgeIds(), List.of());
        showCycleAndTopoSummary();

        rcaModel.setRowCount(0);
        for (Finding f : currentFindings) {
            rcaModel.addRow(new Object[]{
                    f.getRuleCode(), f.getTitle(), Math.round(f.getConfidenceScore() * 100) + "%",
                    f.getPriorityLevel(), String.join(", ", f.getRelatedEventIds())
            });
        }
    }

    private void addRelationship(boolean requireAcyclicTree) {
        Investigation inv = controller.getActiveInvestigation();
        String src = (String) cmbSourceEvent.getSelectedItem();
        String tgt = (String) cmbTargetEvent.getSelectedItem();
        if (inv == null || src == null || tgt == null) return;
        if (src.equals(tgt)) {
            JOptionPane.showMessageDialog(this, "Cannot link an event to itself.", "Invalid Edge", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (requireAcyclicTree && currentSummary != null
                && controller.getService().getDependencyEngine().wouldIntroduceCycle(currentSummary.graph(), src, tgt)) {
            JOptionPane.showMessageDialog(this,
                    "Adding " + src + " -> " + tgt + " would create a cycle, which is prohibited in the Causal Tree structure.",
                    "Cycle Prevented", JOptionPane.WARNING_MESSAGE);
            return;
        }
        Dependency dep = new Dependency(
                "DEP-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase(),
                inv.getId(), src, tgt, (DependencyType) cmbDepType.getSelectedItem(),
                chkConfirmed.isSelected(), 1.0, ((DependencyType) cmbDepType.getSelectedItem()).getDisplayName(), "User-defined"
        );
        controller.getService().saveDependency(dep);
        refreshAnalysis();
    }

    private void runGraphTraversal(boolean isDfs) {
        if (currentSummary == null) return;
        String start = (String) cmbSourceEvent.getSelectedItem();
        if (start == null) return;
        List<String> order = isDfs
                ? controller.getService().getDependencyEngine().runDfs(currentSummary.graph(), start)
                : controller.getService().getDependencyEngine().runBfs(currentSummary.graph(), start);
        graphPanel.setHighlightedNodes(order);
        txtGraphAlgoOutput.setText((isDfs ? "DFS" : "BFS") + " traversal from " + start + ":\n" + String.join(" -> ", order));
    }

    private void showShortestPath() {
        if (currentSummary == null) return;
        String src = (String) cmbSourceEvent.getSelectedItem();
        String tgt = (String) cmbTargetEvent.getSelectedItem();
        if (src == null || tgt == null) return;
        List<String> path = controller.getService().getDependencyEngine().findShortestPath(currentSummary.graph(), src, tgt);
        graphPanel.setHighlightedNodes(path);
        txtGraphAlgoOutput.setText(path.isEmpty()
                ? "No directed dependency path exists from " + src + " to " + tgt + "."
                : "Shortest BFS dependency path: " + String.join(" -> ", path));
    }

    private void showCycleAndTopoSummary() {
        if (currentSummary == null) return;
        StringBuilder sb = new StringBuilder();
        sb.append("Nodes: ").append(currentSummary.graph().getNodeCount())
          .append(" | Edges: ").append(currentSummary.graph().getEdgeCount())
          .append(" (Confirmed: ").append(currentSummary.confirmedEdgeCount())
          .append(", Inferred: ").append(currentSummary.inferredEdgeCount()).append(")\n");
        sb.append("Cycles Detected: ").append(currentSummary.cycles().size());
        if (!currentSummary.cycles().isEmpty()) {
            sb.append(" -> ").append(currentSummary.cycles());
        }
        sb.append("\nTopological Sort: ").append(currentSummary.topologicalResult().explanation());
        if (currentSummary.topologicalResult().acyclic()) {
            sb.append("\nOrder: ").append(String.join(" -> ", currentSummary.topologicalResult().orderedNodeIds()));
        }
        txtGraphAlgoOutput.setText(sb.toString());
    }

    private void runBackgroundRca() {
        Investigation inv = controller.getActiveInvestigation();
        if (inv == null) return;
        controller.setBusy(true, "Running rule-based root cause analysis...");
        new SwingWorker<List<Finding>, Void>() {
            @Override
            protected List<Finding> doInBackground() {
                return controller.getService().recomputeFindings(inv.getId(), (String) cmbFocalEvent.getSelectedItem());
            }

            @Override
            protected void done() {
                refreshAnalysis();
                controller.setBusy(false, "Root cause hypotheses updated.");
            }
        }.execute();
    }

    private void showEventDetails(Event ev) {
        txtInspector.setText(
                "Selected Event: " + ev.getId() + " — " + ev.getName() + "\n"
                        + "Timestamp: " + ev.getTimestamp() + " | Component: " + ev.getSourceComponent()
                        + " | Type: " + ev.getEventType() + " | Severity: " + ev.getSeverity()
                        + " | State: " + ev.getComponentState() + "\n"
                        + "Description: " + ev.getDescription()
        );
    }
}
