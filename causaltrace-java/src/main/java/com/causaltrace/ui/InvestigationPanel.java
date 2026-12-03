package com.causaltrace.ui;

import com.causaltrace.controller.InvestigationController;
import com.causaltrace.model.Investigation;
import com.causaltrace.model.InvestigationStatus;
import com.causaltrace.visualization.ThemePalette;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.List;

/**
 * Investigation Management module supporting Create New Investigation, domain/category tagging,
 * open/launch automatic investigation, rename/edit, delete with confirmation, and SQLite persistence.
 */
public class InvestigationPanel extends JPanel {

    private final InvestigationController controller;
    private final DefaultTableModel tableModel = new DefaultTableModel(
            new Object[]{"ID", "Title", "Domain", "Status", "Created", "Updated"}, 0) {
        @Override public boolean isCellEditable(int row, int col) { return false; }
    };
    private final JTable table = new JTable(tableModel);
    private final JTextField txtTitle = new JTextField(24);
    private final JComboBox<String> cmbCategory = new JComboBox<>(new String[]{
            "E-commerce", "Education", "Banking", "Cloud & Infrastructure", "Healthcare", "General"
    });
    private final JComboBox<InvestigationStatus> cmbStatus = new JComboBox<>(InvestigationStatus.values());
    private final JTextArea txtDescription = new JTextArea(3, 24);
    private final JTextArea txtNotes = new JTextArea(3, 24);
    private List<Investigation> loadedList = List.of();
    private Investigation selectedForEdit;

    public InvestigationPanel(InvestigationController controller) {
        this.controller = controller;
        cmbCategory.setEditable(true);
        setLayout(new BorderLayout(16, 16));
        setBackground(ThemePalette.bgCanvas());
        setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        JPanel topHeader = new JPanel(new BorderLayout());
        topHeader.setOpaque(false);
        topHeader.add(ThemePalette.titleLabel("Investigation Cases & Scenario Builder"), BorderLayout.WEST);
        JButton btnCreateNew = ThemePalette.primaryButton("+ Create New Investigation");
        btnCreateNew.addActionListener(e -> {
            clearForm();
            txtTitle.requestFocusInWindow();
        });
        topHeader.add(btnCreateNew, BorderLayout.EAST);

        add(topHeader, BorderLayout.NORTH);
        add(buildTableSection(), BorderLayout.CENTER);
        add(buildFormSection(), BorderLayout.EAST);
        refreshList();
    }

    private JPanel buildTableSection() {
        JPanel card = ThemePalette.createCardPanel();
        card.setLayout(new BorderLayout(10, 10));
        ThemePalette.styleTable(table);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && table.getSelectedRow() >= 0 && table.getSelectedRow() < loadedList.size()) {
                populateForm(loadedList.get(table.getSelectedRow()));
            }
        });

        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        toolbar.setOpaque(false);
        JButton btnOpen = ThemePalette.primaryButton("Open & Add Events");
        btnOpen.addActionListener(e -> openSelected());
        JButton btnLaunch = ThemePalette.secondaryButton("Launch Investigation");
        btnLaunch.addActionListener(e -> launchSelected());
        JButton btnDelete = ThemePalette.secondaryButton("Delete Selected");
        btnDelete.addActionListener(e -> deleteSelected());
        JButton btnReseed = ThemePalette.secondaryButton("Restore Default Scenarios");
        btnReseed.addActionListener(e -> {
            controller.getService().reseedBuiltInScenarios();
            refreshList();
        });

        toolbar.add(btnOpen);
        toolbar.add(btnLaunch);
        toolbar.add(btnDelete);
        toolbar.add(btnReseed);

        card.add(toolbar, BorderLayout.NORTH);
        card.add(new JScrollPane(table), BorderLayout.CENTER);
        return card;
    }

    private JPanel buildFormSection() {
        JPanel card = ThemePalette.createCardPanel();
        card.setLayout(new GridBagLayout());
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(6, 6, 6, 6);
        gc.fill = GridBagConstraints.HORIZONTAL;
        gc.anchor = GridBagConstraints.NORTHWEST;

        int row = 0;
        gc.gridx = 0; gc.gridy = row++;
        JLabel hdr = new JLabel("Create / Edit Investigation");
        hdr.setForeground(ThemePalette.textPrimary());
        hdr.setFont(ThemePalette.fontSubheading());
        card.add(hdr, gc);

        gc.gridy = row++; card.add(mutedLabel("Title *"), gc);
        gc.gridy = row++; card.add(txtTitle, gc);
        gc.gridy = row++; card.add(mutedLabel("Domain (select or type custom)"), gc);
        gc.gridy = row++; card.add(cmbCategory, gc);
        gc.gridy = row++; card.add(mutedLabel("Status"), gc);
        gc.gridy = row++; card.add(cmbStatus, gc);
        gc.gridy = row++; card.add(mutedLabel("Scenario Description *"), gc);
        txtDescription.setLineWrap(true); txtDescription.setWrapStyleWord(true);
        gc.gridy = row++; card.add(new JScrollPane(txtDescription), gc);
        gc.gridy = row++; card.add(mutedLabel("Notes & Supporting Evidence"), gc);
        txtNotes.setLineWrap(true); txtNotes.setWrapStyleWord(true);
        gc.gridy = row++; card.add(new JScrollPane(txtNotes), gc);

        JButton btnSave = ThemePalette.primaryButton("Save Investigation");
        btnSave.addActionListener(e -> saveForm());
        gc.gridy = row;
        card.add(btnSave, gc);
        return card;
    }

    private JLabel mutedLabel(String text) {
        JLabel l = new JLabel(text);
        l.setForeground(ThemePalette.textMuted());
        return l;
    }

    public void refreshList() {
        loadedList = controller.getService().listInvestigations();
        tableModel.setRowCount(0);
        for (Investigation inv : loadedList) {
            tableModel.addRow(new Object[]{
                    inv.getId(), inv.getTitle(), inv.getCategory(),
                    inv.getStatus().getDisplayName(), inv.getCreatedAt().toString(), inv.getUpdatedAt().toString()
            });
        }
        if (controller.getActiveInvestigation() == null && !loadedList.isEmpty()) {
            controller.setActiveInvestigation(loadedList.get(0));
        }
    }

    private void populateForm(Investigation inv) {
        selectedForEdit = inv;
        txtTitle.setText(inv.getTitle());
        cmbCategory.setSelectedItem(inv.getCategory());
        cmbStatus.setSelectedItem(inv.getStatus());
        txtDescription.setText(inv.getDescription());
        txtNotes.setText(inv.getNotes());
    }

    private void clearForm() {
        selectedForEdit = null;
        table.clearSelection();
        txtTitle.setText("");
        txtDescription.setText("");
        txtNotes.setText("");
        cmbCategory.setSelectedItem("E-commerce");
        cmbStatus.setSelectedItem(InvestigationStatus.OPEN);
    }

    private void saveForm() {
        String title = txtTitle.getText().trim();
        String desc = txtDescription.getText().trim();
        Object domainObj = cmbCategory.getSelectedItem();
        String domain = domainObj == null ? "General" : domainObj.toString().trim();
        if (title.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Investigation title cannot be empty.", "Validation Error", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (desc.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Scenario description cannot be empty.", "Validation Error", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (selectedForEdit == null) {
            Investigation created = controller.getService().createInvestigation(
                    title, desc, domain.isEmpty() ? "General" : domain, txtNotes.getText().trim()
            );
            controller.setActiveInvestigation(created);
            JOptionPane.showMessageDialog(this, "Investigation created. Add events in Event Explorer and launch analysis.", "Created", JOptionPane.INFORMATION_MESSAGE);
        } else {
            selectedForEdit.setTitle(title);
            selectedForEdit.setCategory(domain.isEmpty() ? "General" : domain);
            selectedForEdit.setStatus((InvestigationStatus) cmbStatus.getSelectedItem());
            selectedForEdit.setDescription(desc);
            selectedForEdit.setNotes(txtNotes.getText().trim());
            controller.getService().saveInvestigation(selectedForEdit);
            controller.setActiveInvestigation(selectedForEdit);
        }
        refreshList();
    }

    private void openSelected() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= loadedList.size()) {
            JOptionPane.showMessageDialog(this, "Select an investigation row first.", "No Selection", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        controller.setActiveInvestigation(loadedList.get(row));
        controller.navigateTo("EVENTS");
    }

    private void launchSelected() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= loadedList.size()) {
            JOptionPane.showMessageDialog(this, "Select an investigation row to launch analysis.", "No Selection", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        Investigation inv = loadedList.get(row);
        controller.setActiveInvestigation(inv);
        controller.getService().recomputeFindings(inv.getId(), null);
        controller.navigateTo("DEPENDENCY_GRAPH");
    }

    private void deleteSelected() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= loadedList.size()) {
            JOptionPane.showMessageDialog(this, "Select an investigation to delete.", "No Selection", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        Investigation target = loadedList.get(row);
        int confirm = JOptionPane.showConfirmDialog(this,
                "Delete investigation '" + target.getTitle() + "' and all associated events, dependencies, and simulations?",
                "Confirm Deletion", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (confirm == JOptionPane.YES_OPTION) {
            controller.getService().deleteInvestigation(target.getId());
            if (target.equals(controller.getActiveInvestigation())) {
                controller.setActiveInvestigation(null);
            }
            clearForm();
            refreshList();
        }
    }
}
