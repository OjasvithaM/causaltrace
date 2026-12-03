package com.causaltrace.ui;

import com.causaltrace.controller.InvestigationController;
import com.causaltrace.model.Investigation;
import com.causaltrace.model.SimulationRun;
import com.causaltrace.service.InvestigationService;
import com.causaltrace.visualization.ActivityChartPanel;
import com.causaltrace.visualization.ThemePalette;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.List;

/**
 * Overview Dashboard computing all metrics directly from SQLite database records.
 */
public class DashboardPanel extends JPanel {

    private final InvestigationController controller;
    private final JLabel lblInvestigations = new JLabel("0");
    private final JLabel lblEvents = new JLabel("0");
    private final JLabel lblDependencies = new JLabel("0");
    private final JLabel lblAnomalies = new JLabel("0");
    private final ActivityChartPanel chartPanel = new ActivityChartPanel();
    private final DefaultTableModel recentInvModel = new DefaultTableModel(
            new Object[]{"ID", "Title", "Category", "Status"}, 0) {
        @Override public boolean isCellEditable(int row, int col) { return false; }
    };
    private final DefaultTableModel recentSimModel = new DefaultTableModel(
            new Object[]{"Run ID", "Experiment", "Modified Outcome"}, 0) {
        @Override public boolean isCellEditable(int row, int col) { return false; }
    };

    public DashboardPanel(InvestigationController controller) {
        this.controller = controller;
        setLayout(new BorderLayout(16, 16));
        setBackground(ThemePalette.bgCanvas());
        setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        add(buildHeaderAndKpis(), BorderLayout.NORTH);
        add(buildCenterContent(), BorderLayout.CENTER);
        refreshData();
    }

    private JPanel buildHeaderAndKpis() {
        JPanel top = new JPanel(new BorderLayout(12, 12));
        top.setOpaque(false);

        JPanel titleRow = new JPanel(new BorderLayout());
        titleRow.setOpaque(false);
        JLabel title = ThemePalette.titleLabel("Investigation Overview Dashboard");
        JLabel subtitle = new JLabel("Live metrics computed from persisted SQLite investigation, event, dependency, and simulation tables");
        subtitle.setForeground(ThemePalette.textMuted());
        subtitle.setFont(ThemePalette.fontBody());

        JPanel textCol = new JPanel(new GridLayout(2, 1, 2, 2));
        textCol.setOpaque(false);
        textCol.add(title);
        textCol.add(subtitle);
        titleRow.add(textCol, BorderLayout.WEST);

        JPanel quickActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        quickActions.setOpaque(false);
        JButton btnNew = ThemePalette.primaryButton("+ Create New Investigation");
        btnNew.addActionListener(e -> controller.navigateTo("INVESTIGATIONS"));
        JButton btnImport = ThemePalette.secondaryButton("Import Events");
        btnImport.addActionListener(e -> controller.navigateTo("EVENTS"));
        JButton btnSamples = ThemePalette.secondaryButton("Restore Default Scenarios");
        btnSamples.addActionListener(e -> {
            controller.getService().reseedBuiltInScenarios();
            refreshData();
            controller.navigateTo("INVESTIGATIONS");
        });
        quickActions.add(btnNew);
        quickActions.add(btnImport);
        quickActions.add(btnSamples);
        titleRow.add(quickActions, BorderLayout.EAST);

        JPanel kpiGrid = new JPanel(new GridLayout(1, 4, 14, 14));
        kpiGrid.setOpaque(false);
        kpiGrid.add(kpiCard("Total Investigations", lblInvestigations, ThemePalette.accentBlue()));
        kpiGrid.add(kpiCard("Events Analyzed", lblEvents, ThemePalette.accentCyan()));
        kpiGrid.add(kpiCard("Dependencies Discovered", lblDependencies, ThemePalette.accentViolet()));
        kpiGrid.add(kpiCard("Rule-Based Hypotheses", lblAnomalies, new java.awt.Color(245, 158, 11)));

        top.add(titleRow, BorderLayout.NORTH);
        top.add(kpiGrid, BorderLayout.CENTER);
        return top;
    }

    private JPanel kpiCard(String caption, JLabel valueLabel, java.awt.Color accent) {
        JPanel card = ThemePalette.createCardPanel();
        card.setLayout(new GridLayout(2, 1, 4, 4));
        JLabel cap = new JLabel(caption);
        cap.setForeground(ThemePalette.textMuted());
        cap.setFont(new Font("SansSerif", Font.BOLD, 12));
        valueLabel.setForeground(accent);
        valueLabel.setFont(new Font("Monospaced", Font.BOLD, 28));
        card.add(cap);
        card.add(valueLabel);
        return card;
    }

    private JPanel buildCenterContent() {
        JPanel center = new JPanel(new BorderLayout(14, 14));
        center.setOpaque(false);
        center.add(chartPanel, BorderLayout.NORTH);

        JPanel tablesRow = new JPanel(new GridLayout(1, 2, 14, 14));
        tablesRow.setOpaque(false);

        JTable invTable = new JTable(recentInvModel);
        ThemePalette.styleTable(invTable);
        JPanel invCard = ThemePalette.createCardPanel();
        invCard.setLayout(new BorderLayout(8, 8));
        JLabel invHdr = new JLabel("Recent Investigations");
        invHdr.setForeground(ThemePalette.textPrimary());
        invHdr.setFont(ThemePalette.fontSubheading());
        invCard.add(invHdr, BorderLayout.NORTH);
        JScrollPane invScroll = new JScrollPane(invTable);
        invScroll.setPreferredSize(new Dimension(360, 180));
        invCard.add(invScroll, BorderLayout.CENTER);

        JTable simTable = new JTable(recentSimModel);
        ThemePalette.styleTable(simTable);
        JPanel simCard = ThemePalette.createCardPanel();
        simCard.setLayout(new BorderLayout(8, 8));
        JLabel simHdr = new JLabel("Recent Counterfactual Experiments");
        simHdr.setForeground(ThemePalette.textPrimary());
        simHdr.setFont(ThemePalette.fontSubheading());
        simCard.add(simHdr, BorderLayout.NORTH);
        JScrollPane simScroll = new JScrollPane(simTable);
        simScroll.setPreferredSize(new Dimension(360, 180));
        simCard.add(simScroll, BorderLayout.CENTER);

        tablesRow.add(invCard);
        tablesRow.add(simCard);
        center.add(tablesRow, BorderLayout.CENTER);
        return center;
    }

    public void refreshData() {
        controller.setBusy(true, "Loading dashboard statistics from SQLite...");
        new SwingWorker<InvestigationService.DashboardStats, Void>() {
            @Override
            protected InvestigationService.DashboardStats doInBackground() {
                return controller.getService().loadDashboardStats();
            }

            @Override
            protected void done() {
                try {
                    InvestigationService.DashboardStats stats = get();
                    lblInvestigations.setText(String.valueOf(stats.totalInvestigations()));
                    lblEvents.setText(String.valueOf(stats.totalEventsAnalyzed()));
                    lblDependencies.setText(String.valueOf(stats.totalDependenciesDiscovered()));
                    lblAnomalies.setText(String.valueOf(stats.totalAnomaliesDetected()));
                    chartPanel.setChartData(stats.allEvents(), stats.statusDistribution());

                    recentInvModel.setRowCount(0);
                    List<Investigation> invs = stats.recentInvestigations();
                    for (int i = 0; i < Math.min(8, invs.size()); i++) {
                        Investigation inv = invs.get(i);
                        recentInvModel.addRow(new Object[]{inv.getId(), inv.getTitle(), inv.getCategory(), inv.getStatus().getDisplayName()});
                    }

                    recentSimModel.setRowCount(0);
                    List<SimulationRun> runs = stats.recentSimulationRuns();
                    for (int i = 0; i < Math.min(8, runs.size()); i++) {
                        SimulationRun r = runs.get(i);
                        recentSimModel.addRow(new Object[]{r.getId(), r.getName(), r.getModifiedOutcomeSummary()});
                    }
                    controller.setBusy(false, "Dashboard synchronized with SQLite.");
                } catch (Exception ex) {
                    controller.setBusy(false, "Error loading dashboard: " + ex.getMessage());
                }
            }
        }.execute();
    }
}
