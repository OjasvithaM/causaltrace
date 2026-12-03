package com.causaltrace.ui;

import com.causaltrace.controller.InvestigationController;
import com.causaltrace.model.Dependency;
import com.causaltrace.model.Event;
import com.causaltrace.model.Finding;
import com.causaltrace.model.Investigation;
import com.causaltrace.model.SimulationRun;
import com.causaltrace.report.ReportGenerator;
import com.causaltrace.visualization.ThemePalette;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JEditorPane;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.io.File;
import java.util.List;

/**
 * Report Generation UI displaying all 10 live investigation report sections
 * and exporting to CSV, JSON, and printable HTML.
 */
public class ReportPanel extends JPanel {

    private final InvestigationController controller;
    private final ReportGenerator reportGenerator = new ReportGenerator();
    private final JEditorPane htmlPreview = new JEditorPane("text/html", "");

    public ReportPanel(InvestigationController controller) {
        this.controller = controller;
        setLayout(new BorderLayout(12, 12));
        setBackground(ThemePalette.bgCanvas());
        setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.add(ThemePalette.titleLabel("Investigation Report Generator"), BorderLayout.WEST);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        JButton btnRefresh = ThemePalette.secondaryButton("Refresh Preview");
        btnRefresh.addActionListener(e -> refreshPreview());
        JButton btnHtml = ThemePalette.primaryButton("Export Printable HTML");
        btnHtml.addActionListener(e -> exportReport("html"));
        JButton btnJson = ThemePalette.secondaryButton("Export JSON");
        btnJson.addActionListener(e -> exportReport("json"));
        JButton btnCsv = ThemePalette.secondaryButton("Export CSV");
        btnCsv.addActionListener(e -> exportReport("csv"));
        actions.add(btnRefresh);
        actions.add(btnCsv);
        actions.add(btnJson);
        actions.add(btnHtml);
        header.add(actions, BorderLayout.EAST);

        add(header, BorderLayout.NORTH);
        htmlPreview.setEditable(false);
        add(new JScrollPane(htmlPreview), BorderLayout.CENTER);

        controller.addActiveInvestigationListener(inv -> refreshPreview());
        refreshPreview();
    }

    public void refreshPreview() {
        Investigation inv = controller.getActiveInvestigation();
        if (inv == null) {
            htmlPreview.setText("<html><body style='font-family:sans-serif;padding:24px;'>No active investigation selected.</body></html>");
            return;
        }
        List<Event> events = controller.getService().listEvents(inv.getId());
        List<Dependency> deps = controller.getService().listDependencies(inv.getId());
        List<Finding> findings = controller.getService().listFindings(inv.getId());
        List<SimulationRun> runs = controller.getService().listSimulationRuns(inv.getId());
        htmlPreview.setText(reportGenerator.buildHtmlReport(inv, events, deps, findings, runs));
        htmlPreview.setCaretPosition(0);
    }

    private void exportReport(String format) {
        Investigation inv = controller.getActiveInvestigation();
        if (inv == null) return;
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File(inv.getId().toLowerCase() + "_report." + format));
        if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            try {
                List<Event> events = controller.getService().listEvents(inv.getId());
                List<Dependency> deps = controller.getService().listDependencies(inv.getId());
                List<Finding> findings = controller.getService().listFindings(inv.getId());
                List<SimulationRun> runs = controller.getService().listSimulationRuns(inv.getId());
                File out = chooser.getSelectedFile();
                switch (format) {
                    case "html" -> reportGenerator.exportHtmlReport(out.toPath(), inv, events, deps, findings, runs);
                    case "json" -> reportGenerator.exportJsonReport(out.toPath(), inv, events, deps, findings, runs);
                    case "csv" -> reportGenerator.exportCsvReport(out.toPath(), inv, events, findings);
                }
                JOptionPane.showMessageDialog(this, "Exported " + format.toUpperCase() + " report to:\n" + out.getAbsolutePath(),
                        "Report Exported", JOptionPane.INFORMATION_MESSAGE);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Export Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }
}
