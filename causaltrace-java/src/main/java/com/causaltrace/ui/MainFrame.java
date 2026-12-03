package com.causaltrace.ui;

import com.causaltrace.controller.InvestigationController;
import com.causaltrace.model.Investigation;
import com.causaltrace.service.InvestigationService;
import com.causaltrace.visualization.ThemePalette;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Primary Java Swing desktop window for CausalTrace with:
 * - Left sidebar navigation (all 10 modules)
 * - Top bar (logo/name, active investigation, global search, notifications, theme toggle, analyst profile)
 * - CardLayout workspace + non-blocking progress/status bar
 */
public class MainFrame extends JFrame {

    private final InvestigationController controller;
    private final CardLayout cardLayout = new CardLayout();
    private final JPanel workspace = new JPanel(cardLayout);

    private final JLabel lblActiveInvestigation = new JLabel("Active: None");
    private final JLabel lblStatus = new JLabel("Ready");
    private final JProgressBar progressBar = new JProgressBar();
    private final JTextField txtGlobalSearch = new JTextField(16);

    private final DashboardPanel dashboardPanel;
    private final InvestigationPanel investigationPanel;
    private final EventExplorerPanel eventExplorerPanel;
    private final AnalysisPanel analysisPanel;
    private final CounterfactualPanel counterfactualPanel;
    private final HistoryPanel historyPanel;
    private final ReportPanel reportPanel;
    private final SettingsPanel settingsPanel;

    private final Map<String, JButton> navButtons = new LinkedHashMap<>();

    public MainFrame(InvestigationService service) {
        super("CausalTrace — The Digital Event Investigation & Counterfactual Simulation Laboratory");
        this.controller = new InvestigationController(service);

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1220, 780));
        setPreferredSize(new Dimension(1420, 880));
        setLayout(new BorderLayout());

        dashboardPanel = new DashboardPanel(controller);
        investigationPanel = new InvestigationPanel(controller);
        eventExplorerPanel = new EventExplorerPanel(controller);
        analysisPanel = new AnalysisPanel(controller);
        counterfactualPanel = new CounterfactualPanel(controller);
        historyPanel = new HistoryPanel(controller);
        reportPanel = new ReportPanel(controller);
        settingsPanel = new SettingsPanel(controller, this::refreshTheme);

        add(buildTopBar(), BorderLayout.NORTH);
        add(buildSidebar(), BorderLayout.WEST);
        add(buildWorkspace(), BorderLayout.CENTER);
        add(buildStatusBar(), BorderLayout.SOUTH);

        wireController();
        if (!service.listInvestigations().isEmpty()) {
            controller.setActiveInvestigation(service.listInvestigations().get(0));
        }
        navigateTo("OVERVIEW");
        pack();
        setLocationRelativeTo(null);
    }

    private JPanel buildTopBar() {
        JPanel bar = new JPanel(new BorderLayout(12, 0));
        bar.setBackground(ThemePalette.bgSidebar());
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, ThemePalette.borderSubtle()),
                BorderFactory.createEmptyBorder(10, 16, 10, 16)
        ));

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        left.setOpaque(false);
        JLabel brand = new JLabel("CausalTrace");
        brand.setForeground(ThemePalette.accentCyan());
        brand.setFont(new Font("SansSerif", Font.BOLD, 17));
        lblActiveInvestigation.setForeground(ThemePalette.textPrimary());
        lblActiveInvestigation.setFont(ThemePalette.fontBody());
        left.add(brand);
        left.add(new JLabel("|") {{ setForeground(ThemePalette.borderSubtle()); }});
        left.add(lblActiveInvestigation);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);
        JButton btnSearch = ThemePalette.secondaryButton("Search");
        btnSearch.addActionListener(e -> performGlobalSearch());
        JButton btnAlerts = ThemePalette.secondaryButton("Findings Alert");
        btnAlerts.addActionListener(e -> {
            Investigation inv = controller.getActiveInvestigation();
            int cnt = inv == null ? 0 : controller.getService().listFindings(inv.getId()).size();
            JOptionPane.showMessageDialog(this,
                    "Active investigation has " + cnt + " rule-based hypothesis finding(s).",
                    "Investigation Notifications", JOptionPane.INFORMATION_MESSAGE);
        });
        JButton btnTheme = ThemePalette.secondaryButton("Theme");
        btnTheme.addActionListener(e -> {
            ThemePalette.highContrastMode = !ThemePalette.highContrastMode;
            refreshTheme();
        });
        JLabel profile = new JLabel("Analyst: Lead Investigator");
        profile.setForeground(ThemePalette.textMuted());
        profile.setFont(ThemePalette.fontBody());

        right.add(txtGlobalSearch);
        right.add(btnSearch);
        right.add(btnAlerts);
        right.add(btnTheme);
        right.add(profile);

        bar.add(left, BorderLayout.WEST);
        bar.add(right, BorderLayout.EAST);
        return bar;
    }

    private JPanel buildSidebar() {
        JPanel side = new JPanel();
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));
        side.setPreferredSize(new Dimension(228, 700));
        side.setBackground(ThemePalette.bgSidebar());
        side.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 0, 1, ThemePalette.borderSubtle()),
                BorderFactory.createEmptyBorder(14, 10, 14, 10)
        ));

        JLabel tagline = new JLabel("<html><span style='color:#94a3b8;font-size:10px;'>Don't Just See What Failed.<br>Reconstruct Why It Failed.</span></html>");
        tagline.setAlignmentX(Component.LEFT_ALIGNMENT);
        side.add(tagline);
        side.add(Box.createVerticalStrut(14));

        addNavButton(side, "OVERVIEW", "Overview");
        addNavButton(side, "INVESTIGATIONS", "Investigations");
        addNavButton(side, "EVENTS", "Event Explorer");
        addNavButton(side, "TIMELINE", "Event Timeline");
        addNavButton(side, "CAUSAL_TREE", "Causal Tree");
        addNavButton(side, "DEPENDENCY_GRAPH", "Dependency Graph");
        addNavButton(side, "RCA", "Root Cause Analysis");
        addNavButton(side, "COUNTERFACTUAL", "Counterfactual Lab");
        addNavButton(side, "HISTORY", "Experiment History");
        addNavButton(side, "REPORTS", "Reports");
        addNavButton(side, "SETTINGS", "Settings");

        side.add(Box.createVerticalGlue());
        return side;
    }

    private void addNavButton(JPanel side, String key, String label) {
        JButton btn = new JButton(label);
        btn.setHorizontalAlignment(SwingConstants.LEFT);
        btn.setMaximumSize(new Dimension(206, 36));
        btn.setPreferredSize(new Dimension(206, 36));
        btn.setFocusPainted(false);
        btn.setFont(new Font("SansSerif", Font.BOLD, 12));
        btn.setBackground(ThemePalette.bgSidebar());
        btn.setForeground(ThemePalette.textMuted());
        btn.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
        btn.setAlignmentX(Component.LEFT_ALIGNMENT);
        btn.addActionListener(e -> navigateTo(key));
        navButtons.put(key, btn);
        side.add(btn);
        side.add(Box.createVerticalStrut(4));
    }

    private JPanel buildWorkspace() {
        workspace.setBackground(ThemePalette.bgCanvas());
        workspace.add(dashboardPanel, "OVERVIEW");
        workspace.add(investigationPanel, "INVESTIGATIONS");
        workspace.add(eventExplorerPanel, "EVENTS");
        workspace.add(analysisPanel, "ANALYSIS");
        workspace.add(counterfactualPanel, "COUNTERFACTUAL");
        workspace.add(historyPanel, "HISTORY");
        workspace.add(reportPanel, "REPORTS");
        workspace.add(settingsPanel, "SETTINGS");
        return workspace;
    }

    private JPanel buildStatusBar() {
        JPanel status = new JPanel(new BorderLayout(10, 0));
        status.setBackground(ThemePalette.bgSidebar());
        status.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, ThemePalette.borderSubtle()),
                BorderFactory.createEmptyBorder(6, 14, 6, 14)
        ));
        lblStatus.setForeground(ThemePalette.textMuted());
        lblStatus.setFont(ThemePalette.fontMono());
        progressBar.setPreferredSize(new Dimension(140, 14));
        progressBar.setVisible(false);
        status.add(lblStatus, BorderLayout.WEST);
        status.add(progressBar, BorderLayout.EAST);
        return status;
    }

    private void wireController() {
        controller.setNavigationHandler(this::navigateTo);
        controller.setBusyHandler(busy -> SwingUtilities.invokeLater(() -> {
            progressBar.setIndeterminate(busy);
            progressBar.setVisible(busy);
        }));
        controller.setStatusHandler(msg -> SwingUtilities.invokeLater(() -> lblStatus.setText(msg)));
        controller.addActiveInvestigationListener(inv -> SwingUtilities.invokeLater(() ->
                lblActiveInvestigation.setText(inv == null ? "Active: None" : "Active: " + inv.getTitle() + " [" + inv.getId() + "]")
        ));
    }

    public void navigateTo(String key) {
        for (Map.Entry<String, JButton> entry : navButtons.entrySet()) {
            boolean active = entry.getKey().equals(key);
            entry.getValue().setBackground(active ? ThemePalette.accentBlue() : ThemePalette.bgSidebar());
            entry.getValue().setForeground(active ? Color.WHITE : ThemePalette.textMuted());
        }
        switch (key) {
            case "OVERVIEW" -> { dashboardPanel.refreshData(); cardLayout.show(workspace, "OVERVIEW"); }
            case "INVESTIGATIONS" -> { investigationPanel.refreshList(); cardLayout.show(workspace, "INVESTIGATIONS"); }
            case "EVENTS" -> { eventExplorerPanel.refreshEvents(); cardLayout.show(workspace, "EVENTS"); }
            case "TIMELINE" -> { analysisPanel.refreshAnalysis(); analysisPanel.selectTab(0); cardLayout.show(workspace, "ANALYSIS"); }
            case "CAUSAL_TREE" -> { analysisPanel.refreshAnalysis(); analysisPanel.selectTab(1); cardLayout.show(workspace, "ANALYSIS"); }
            case "DEPENDENCY_GRAPH" -> { analysisPanel.refreshAnalysis(); analysisPanel.selectTab(2); cardLayout.show(workspace, "ANALYSIS"); }
            case "RCA" -> { analysisPanel.refreshAnalysis(); analysisPanel.selectTab(3); cardLayout.show(workspace, "ANALYSIS"); }
            case "COUNTERFACTUAL" -> { counterfactualPanel.resetScenario(); cardLayout.show(workspace, "COUNTERFACTUAL"); }
            case "HISTORY" -> { historyPanel.refreshHistory(); cardLayout.show(workspace, "HISTORY"); }
            case "REPORTS" -> { reportPanel.refreshPreview(); cardLayout.show(workspace, "REPORTS"); }
            case "SETTINGS" -> cardLayout.show(workspace, "SETTINGS");
            default -> cardLayout.show(workspace, "OVERVIEW");
        }
    }

    private void performGlobalSearch() {
        String q = txtGlobalSearch.getText().trim().toLowerCase();
        if (q.isEmpty()) return;
        for (Investigation inv : controller.getService().listInvestigations()) {
            if (inv.getTitle().toLowerCase().contains(q) || inv.getId().toLowerCase().contains(q)
                    || inv.getCategory().toLowerCase().contains(q)) {
                controller.setActiveInvestigation(inv);
                navigateTo("EVENTS");
                return;
            }
        }
        JOptionPane.showMessageDialog(this, "No investigation matched '" + txtGlobalSearch.getText() + "'.",
                "Global Search", JOptionPane.INFORMATION_MESSAGE);
    }

    private void refreshTheme() {
        SwingUtilities.updateComponentTreeUI(this);
        repaint();
    }
}
