package com.causaltrace.ui;

import com.causaltrace.controller.InvestigationController;
import com.causaltrace.model.Dependency;
import com.causaltrace.model.DependencyType;
import com.causaltrace.model.Event;
import com.causaltrace.model.EventType;
import com.causaltrace.model.Investigation;
import com.causaltrace.model.Severity;
import com.causaltrace.visualization.ThemePalette;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.io.File;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Event Explorer module providing filtering, manual creation & editing (including NOMINAL, DEGRADED, FAILED, PENDING),
 * dependency linking with validation, automatic sample generation, CSV/JSON import/export, and deletion.
 */
public class EventExplorerPanel extends JPanel {

    private final InvestigationController controller;
    private final DefaultTableModel model = new DefaultTableModel(
            new Object[]{"ID", "Timestamp", "Name", "Type", "Component", "Severity", "Status"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);

    private final JTextField txtSearch = new JTextField(14);
    private final JComboBox<String> cmbTypeFilter = new JComboBox<>();
    private final JComboBox<String> cmbSeverityFilter = new JComboBox<>();

    private final JTextField txtEventId = new JTextField(10);
    private final JTextField txtEventName = new JTextField(14);
    private final JComboBox<EventType> cmbEventType = new JComboBox<>(EventType.values());
    private final JComboBox<Severity> cmbSeverity = new JComboBox<>(Severity.values());
    private final JComboBox<String> cmbStatus = new JComboBox<>(new String[]{"NOMINAL", "DEGRADED", "FAILED", "PENDING"});
    private final JTextField txtComponent = new JTextField("Order Service", 12);
    private final JTextField txtTimestamp = new JTextField(Instant.now().toString(), 18);
    private final JTextField txtDesc = new JTextField(20);

    private final JComboBox<String> cmbDepSrc = new JComboBox<>();
    private final JComboBox<String> cmbDepTgt = new JComboBox<>();
    private final JComboBox<DependencyType> cmbDepType = new JComboBox<>(DependencyType.values());
    private final JCheckBox chkDepConfirmed = new JCheckBox("Confirmed", true);

    private List<Event> allEvents = List.of();
    private String editingEventId = null;

    public EventExplorerPanel(InvestigationController controller) {
        this.controller = controller;
        setLayout(new BorderLayout(14, 14));
        setBackground(ThemePalette.bgCanvas());
        setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        add(buildTopToolbar(), BorderLayout.NORTH);
        add(buildTablePanel(), BorderLayout.CENTER);
        add(buildBottomEditors(), BorderLayout.SOUTH);

        table.getSelectionModel().addListSelectionListener(e -> {
            int row = table.getSelectedRow();
            if (!e.getValueIsAdjusting() && row >= 0) {
                String id = (String) model.getValueAt(row, 0);
                allEvents.stream().filter(ev -> ev.getId().equals(id)).findFirst().ifPresent(this::loadIntoForm);
            }
        });

        controller.addActiveInvestigationListener(inv -> refreshEvents());
        refreshEvents();
    }

    private JPanel buildTopToolbar() {
        JPanel top = new JPanel(new BorderLayout(8, 8));
        top.setOpaque(false);
        top.add(ThemePalette.titleLabel("Event Explorer & Dataset Ingestion"), BorderLayout.NORTH);

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        controls.setOpaque(false);

        cmbTypeFilter.addItem("ALL_TYPES");
        for (EventType t : EventType.values()) cmbTypeFilter.addItem(t.name());

        cmbSeverityFilter.addItem("ALL_SEVERITIES");
        for (Severity s : Severity.values()) cmbSeverityFilter.addItem(s.name());

        JButton btnFilter = ThemePalette.secondaryButton("Apply Filters");
        btnFilter.addActionListener(e -> applyFilters());
        JButton btnLaunch = ThemePalette.primaryButton("Launch Investigation");
        btnLaunch.addActionListener(e -> launchInvestigation());
        JButton btnImportCsv = ThemePalette.secondaryButton("Import CSV");
        btnImportCsv.addActionListener(e -> importCsv());
        JButton btnImportJson = ThemePalette.secondaryButton("Import JSON");
        btnImportJson.addActionListener(e -> importJson());
        JButton btnExportCsv = ThemePalette.secondaryButton("Export CSV");
        btnExportCsv.addActionListener(e -> exportCsv());
        JButton btnDelete = ThemePalette.secondaryButton("Delete Event");
        btnDelete.addActionListener(e -> deleteSelectedEvent());

        controls.add(new JLabel("Search:") {{ setForeground(ThemePalette.textMuted()); }});
        controls.add(txtSearch);
        controls.add(cmbTypeFilter);
        controls.add(cmbSeverityFilter);
        controls.add(btnFilter);
        controls.add(btnImportCsv);
        controls.add(btnImportJson);
        controls.add(btnExportCsv);
        controls.add(btnDelete);
        controls.add(btnLaunch);

        top.add(controls, BorderLayout.CENTER);
        return top;
    }

    private JPanel buildTablePanel() {
        JPanel card = ThemePalette.createCardPanel();
        card.setLayout(new BorderLayout());
        ThemePalette.styleTable(table);
        card.add(new JScrollPane(table), BorderLayout.CENTER);
        return card;
    }

    private JPanel buildBottomEditors() {
        JPanel wrapper = new JPanel(new BorderLayout(8, 8));
        wrapper.setOpaque(false);

        JPanel eventCard = ThemePalette.createCardPanel();
        eventCard.setLayout(new GridLayout(3, 6, 8, 6));
        eventCard.add(new JLabel("Event ID *") {{ setForeground(ThemePalette.textMuted()); }});
        eventCard.add(new JLabel("Event Name *") {{ setForeground(ThemePalette.textMuted()); }});
        eventCard.add(new JLabel("Type / Severity") {{ setForeground(ThemePalette.textMuted()); }});
        eventCard.add(new JLabel("Component *") {{ setForeground(ThemePalette.textMuted()); }});
        eventCard.add(new JLabel("Status / Timestamp *") {{ setForeground(ThemePalette.textMuted()); }});
        eventCard.add(new JLabel("Description / Save") {{ setForeground(ThemePalette.textMuted()); }});

        eventCard.add(txtEventId);
        eventCard.add(txtEventName);
        JPanel typeSev = new JPanel(new GridLayout(1, 2, 4, 0));
        typeSev.setOpaque(false);
        typeSev.add(cmbEventType);
        typeSev.add(cmbSeverity);
        eventCard.add(typeSev);
        eventCard.add(txtComponent);
        JPanel stTs = new JPanel(new GridLayout(1, 2, 4, 0));
        stTs.setOpaque(false);
        stTs.add(cmbStatus);
        stTs.add(txtTimestamp);
        eventCard.add(stTs);
        eventCard.add(txtDesc);

        JButton btnSaveEvent = ThemePalette.primaryButton("Save Event");
        btnSaveEvent.addActionListener(e -> saveEventFromForm());
        JButton btnClearForm = ThemePalette.secondaryButton("New Event");
        btnClearForm.addActionListener(e -> clearEventForm());
        JButton btnSampleBurst = ThemePalette.secondaryButton("Generate Sample Events");
        btnSampleBurst.addActionListener(e -> generateSampleEvents());

        eventCard.add(btnClearForm);
        eventCard.add(btnSaveEvent);
        eventCard.add(btnSampleBurst);
        eventCard.add(new JLabel(""));
        eventCard.add(new JLabel(""));
        eventCard.add(new JLabel(""));

        JPanel depCard = ThemePalette.createCardPanel();
        depCard.setLayout(new FlowLayout(FlowLayout.LEFT, 8, 2));
        depCard.add(new JLabel("Add Dependency:") {{ setForeground(ThemePalette.textMuted()); }});
        depCard.add(cmbDepSrc);
        depCard.add(new JLabel("->") {{ setForeground(ThemePalette.textMuted()); }});
        depCard.add(cmbDepTgt);
        depCard.add(cmbDepType);
        chkDepConfirmed.setOpaque(false);
        chkDepConfirmed.setForeground(ThemePalette.textPrimary());
        depCard.add(chkDepConfirmed);
        JButton btnLinkDep = ThemePalette.secondaryButton("Link Events");
        btnLinkDep.addActionListener(e -> addDependencyLink());
        depCard.add(btnLinkDep);

        wrapper.add(eventCard, BorderLayout.CENTER);
        wrapper.add(depCard, BorderLayout.SOUTH);
        return wrapper;
    }

    public void refreshEvents() {
        Investigation inv = controller.getActiveInvestigation();
        if (inv == null) {
            allEvents = List.of();
            model.setRowCount(0);
            cmbDepSrc.removeAllItems();
            cmbDepTgt.removeAllItems();
            return;
        }
        allEvents = controller.getService().listEvents(inv.getId());
        cmbDepSrc.removeAllItems();
        cmbDepTgt.removeAllItems();
        for (Event e : allEvents) {
            cmbDepSrc.addItem(e.getId());
            cmbDepTgt.addItem(e.getId());
        }
        if (txtEventId.getText().isBlank()) {
            txtEventId.setText("EVT-USR-" + String.format("%02d", allEvents.size() + 1));
        }
        applyFilters();
    }

    private void loadIntoForm(Event ev) {
        editingEventId = ev.getId();
        txtEventId.setText(ev.getId());
        txtEventId.setEditable(false);
        txtEventName.setText(ev.getName());
        cmbEventType.setSelectedItem(ev.getEventType());
        cmbSeverity.setSelectedItem(ev.getSeverity());
        cmbStatus.setSelectedItem(ev.getComponentState());
        txtComponent.setText(ev.getSourceComponent());
        txtTimestamp.setText(ev.getTimestamp().toString());
        txtDesc.setText(ev.getDescription());
    }

    private void clearEventForm() {
        editingEventId = null;
        table.clearSelection();
        txtEventId.setEditable(true);
        txtEventId.setText("EVT-USR-" + String.format("%02d", allEvents.size() + 1));
        txtEventName.setText("");
        txtDesc.setText("");
        txtTimestamp.setText(Instant.now().toString());
        cmbStatus.setSelectedItem("NOMINAL");
    }

    private void applyFilters() {
        String typeStr = (String) cmbTypeFilter.getSelectedItem();
        EventType type = (typeStr == null || "ALL_TYPES".equals(typeStr)) ? null : EventType.fromString(typeStr);
        String sevStr = (String) cmbSeverityFilter.getSelectedItem();
        Severity minSev = (sevStr == null || "ALL_SEVERITIES".equals(sevStr)) ? null : Severity.fromString(sevStr);

        List<Event> filtered = controller.getService().getEventEngine().filterEvents(
                allEvents, type, minSev, null, null, null, txtSearch.getText());
        model.setRowCount(0);
        for (Event e : filtered) {
            model.addRow(new Object[]{
                    e.getId(), e.getTimestamp().toString(), e.getName(), e.getEventType().name(),
                    e.getSourceComponent(), e.getSeverity().name(), e.getComponentState()
            });
        }
    }

    private void saveEventFromForm() {
        Investigation inv = controller.getActiveInvestigation();
        if (inv == null) {
            JOptionPane.showMessageDialog(this, "Open or create an investigation first.", "No Active Investigation", JOptionPane.WARNING_MESSAGE);
            return;
        }
        try {
            String eventId = txtEventId.getText().trim();
            if (eventId.isEmpty()) {
                throw new IllegalArgumentException("Event ID is required.");
            }
            if (editingEventId == null && allEvents.stream().anyMatch(e -> e.getId().equalsIgnoreCase(eventId))) {
                throw new IllegalArgumentException("Duplicate Event ID '" + eventId + "'. Choose a unique ID.");
            }
            Instant ts = controller.getService().getEventEngine().parseTimestamp(txtTimestamp.getText());
            Event ev = new Event(
                    eventId,
                    inv.getId(),
                    txtEventName.getText().trim(),
                    (EventType) cmbEventType.getSelectedItem(),
                    txtDesc.getText().trim(),
                    ts,
                    txtComponent.getText().trim(),
                    (Severity) cmbSeverity.getSelectedItem(),
                    "manual-proc",
                    List.of(),
                    Map.of("origin", "user"),
                    (String) cmbStatus.getSelectedItem()
            );
            controller.getService().saveEvent(ev);
            clearEventForm();
            refreshEvents();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Validation Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void addDependencyLink() {
        Investigation inv = controller.getActiveInvestigation();
        String src = (String) cmbDepSrc.getSelectedItem();
        String tgt = (String) cmbDepTgt.getSelectedItem();
        if (inv == null || src == null || tgt == null) {
            JOptionPane.showMessageDialog(this, "At least two events must exist before creating a dependency.", "Dependency Validation", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (src.equals(tgt)) {
            JOptionPane.showMessageDialog(this, "Source and target events cannot be identical.", "Dependency Validation", JOptionPane.WARNING_MESSAGE);
            return;
        }
        DependencyType dtype = (DependencyType) cmbDepType.getSelectedItem();
        Dependency dep = new Dependency(
                "DEP-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase(),
                inv.getId(), src, tgt, dtype, chkDepConfirmed.isSelected(), 1.0,
                dtype.getDisplayName(), "User-defined dependency"
        );
        controller.getService().saveDependency(dep);
        JOptionPane.showMessageDialog(this, "Linked " + src + " -> " + tgt + " (" + dtype.getDisplayName() + ").", "Dependency Added", JOptionPane.INFORMATION_MESSAGE);
    }

    private void launchInvestigation() {
        Investigation inv = controller.getActiveInvestigation();
        if (inv == null) return;
        controller.getService().recomputeFindings(inv.getId(), null);
        controller.navigateTo("DEPENDENCY_GRAPH");
    }

    private void generateSampleEvents() {
        Investigation inv = controller.getActiveInvestigation();
        if (inv == null) return;
        Instant base = Instant.now();
        List<Event> generated = new ArrayList<>();
        for (int i = 1; i <= 4; i++) {
            generated.add(new Event(
                    "EVT-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase(),
                    inv.getId(),
                    "Generated Worker Probe #" + i,
                    i == 4 ? EventType.ERROR : EventType.DEPENDENCY_CHECK,
                    "Auto-generated synthetic telemetry event #" + i,
                    base.plusSeconds(i * 4L),
                    "worker-node-" + ((i % 2) + 1),
                    i == 4 ? Severity.HIGH : Severity.MEDIUM,
                    "pid-gen-" + i,
                    List.of(),
                    Map.of("synthetic", "true"),
                    i == 4 ? "FAILED" : "DEGRADED"
            ));
        }
        controller.getService().saveEventsBatch(inv.getId(), generated);
        refreshEvents();
    }

    private void importCsv() {
        Investigation inv = controller.getActiveInvestigation();
        if (inv == null) return;
        JFileChooser chooser = new JFileChooser();
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            File file = chooser.getSelectedFile();
            try {
                Set<String> existing = new HashSet<>();
                allEvents.forEach(e -> existing.add(e.getId()));
                List<Event> imported = controller.getService().getEventEngine().importFromCsv(file.toPath(), inv.getId(), existing);
                controller.getService().saveEventsBatch(inv.getId(), imported);
                refreshEvents();
                JOptionPane.showMessageDialog(this, "Imported " + imported.size() + " validated events.", "CSV Import Complete", JOptionPane.INFORMATION_MESSAGE);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "CSV Import Validation Failed", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void importJson() {
        Investigation inv = controller.getActiveInvestigation();
        if (inv == null) return;
        JFileChooser chooser = new JFileChooser();
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            File file = chooser.getSelectedFile();
            try {
                Set<String> existing = new HashSet<>();
                allEvents.forEach(e -> existing.add(e.getId()));
                List<Event> imported = controller.getService().getEventEngine().importFromJson(file.toPath(), inv.getId(), existing);
                controller.getService().saveEventsBatch(inv.getId(), imported);
                refreshEvents();
                JOptionPane.showMessageDialog(this, "Imported " + imported.size() + " validated events.", "JSON Import Complete", JOptionPane.INFORMATION_MESSAGE);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "JSON Import Validation Failed", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void exportCsv() {
        if (allEvents.isEmpty()) return;
        JFileChooser chooser = new JFileChooser();
        if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            try {
                controller.getService().getEventEngine().exportToCsv(chooser.getSelectedFile().toPath(), allEvents);
                JOptionPane.showMessageDialog(this, "Events exported to CSV successfully.", "Export Complete", JOptionPane.INFORMATION_MESSAGE);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Export Failed", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void deleteSelectedEvent() {
        Investigation inv = controller.getActiveInvestigation();
        int row = table.getSelectedRow();
        if (inv == null || row < 0) return;
        String eventId = (String) model.getValueAt(row, 0);
        int confirm = JOptionPane.showConfirmDialog(this, "Delete event " + eventId + "?", "Confirm", JOptionPane.YES_NO_OPTION);
        if (confirm == JOptionPane.YES_OPTION) {
            controller.getService().deleteEvent(inv.getId(), eventId);
            clearEventForm();
            refreshEvents();
        }
    }
}
