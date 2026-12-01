package reposcope.presentation;

import reposcope.application.RepositoryListener;
import reposcope.application.RepositoryService;
import reposcope.domain.DiffLine;
import reposcope.domain.FileDiff;
import reposcope.domain.Repository;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.List;

/** Unified diff viewer for working tree, staged changes, commits and branches. */
public final class DiffPanel extends JPanel {

    private enum Source {
        WORKING_TREE("Working tree"),
        STAGED("Staged changes"),
        COMMIT("Commit"),
        BRANCHES("Branches");

        private final String label;

        Source(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private final RepositoryService service;
    private final DefaultTableModel diffModel = Models.readOnly("File", "Line", "Type", "Content");
    private final JTable diffTable = new JTable(diffModel);
    private final JComboBox<Source> sourceCombo = new JComboBox<>(Source.values());
    private final JTextField pathField = new JTextField(20);
    private final JTextField ref1Field = new JTextField(18);
    private final JTextField ref2Field = new JTextField(18);
    private final JLabel ref1Label = new JLabel("Commit / From:");
    private final JLabel ref2Label = new JLabel("To branch:");
    private final JLabel messageLabel = new JLabel(" ");
    private final JButton refreshButton = new JButton("Show diff");
    private final TaskSupport tasks;

    public DiffPanel(RepositoryService service) {
        super(new BorderLayout());
        this.service = service;
        this.tasks = new TaskSupport(this, messageLabel, () -> { }, this::setBusy);

        buildLayout();
        diffTable.setDefaultRenderer(Object.class, new DiffRenderer());
        sourceCombo.addActionListener(event -> updateRefFields());
        refreshButton.addActionListener(event -> tasks.run("Loading diff...", this::loadDiff, () -> { }));
        updateRefFields();

        service.addListener(new RepositoryListener() {
            @Override
            public void repositoryChanged(Repository repository) {
                SwingUtilities.invokeLater(DiffPanel.this::refresh);
            }
        });
    }

    private void buildLayout() {
        JPanel controls = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 4, 4, 4);
        c.anchor = GridBagConstraints.WEST;

        c.gridx = 0;
        c.gridy = 0;
        controls.add(new JLabel("Source:"), c);
        c.gridx = 1;
        controls.add(sourceCombo, c);
        c.gridx = 2;
        controls.add(refreshButton, c);

        c.gridx = 0;
        c.gridy = 1;
        controls.add(new JLabel("Path filter:"), c);
        c.gridx = 1;
        controls.add(pathField, c);

        c.gridy = 2;
        c.gridx = 0;
        controls.add(ref1Label, c);
        c.gridx = 1;
        controls.add(ref1Field, c);
        c.gridx = 2;
        controls.add(ref2Label, c);
        c.gridx = 3;
        controls.add(ref2Field, c);

        JPanel top = new JPanel(new BorderLayout());
        top.add(controls, BorderLayout.NORTH);
        top.add(new JLabel("Added lines are green; removed lines are red."), BorderLayout.SOUTH);
        add(top, BorderLayout.NORTH);

        add(Models.borderedTable("Unified diff", diffTable), BorderLayout.CENTER);

        messageLabel.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
        add(messageLabel, BorderLayout.SOUTH);
    }

    private void updateRefFields() {
        Source source = (Source) sourceCombo.getSelectedItem();
        boolean needsRef1 = source == Source.COMMIT || source == Source.BRANCHES;
        boolean needsRef2 = source == Source.BRANCHES;
        ref1Label.setEnabled(needsRef1);
        ref1Field.setEnabled(needsRef1);
        ref2Label.setEnabled(needsRef2);
        ref2Field.setEnabled(needsRef2);
        if (source == Source.BRANCHES) {
            ref1Label.setText("From branch:");
        } else {
            ref1Label.setText("Commit ID:");
        }
    }

    private void loadDiff() {
        if (service.currentRepository().isEmpty()) {
            messageLabel.setText("Open or initialize a repository to begin");
            return;
        }
        Source source = (Source) sourceCombo.getSelectedItem();
        String path = pathField.getText().trim();

        List<FileDiff> diffs = switch (source) {
            case WORKING_TREE -> service.workingTreeDiff(path);
            case STAGED -> service.stagedDiff(path);
            case COMMIT -> service.commitDiff(require(ref1Field, "commit ID"), path);
            case BRANCHES -> service.branchDiff(
                    require(ref1Field, "from branch"), require(ref2Field, "to branch"), path);
        };

        diffModel.setRowCount(0);
        for (FileDiff diff : diffs) {
            for (DiffLine line : diff.lines()) {
                diffModel.addRow(new Object[]{
                        diff.path(),
                        lineNumber(line),
                        line.kind().name(),
                        line.text()
                });
            }
        }
        messageLabel.setText(diffs.size() + " file(s) in diff");
    }

    private String require(JTextField field, String label) {
        String value = field.getText().trim();
        if (value.isEmpty()) {
            throw new IllegalArgumentException("Enter a " + label);
        }
        return value;
    }

    private String lineNumber(DiffLine line) {
        return switch (line.kind()) {
            case ADDED -> "+" + line.newLine();
            case REMOVED -> "-" + line.oldLine();
            case CONTEXT -> String.valueOf(line.oldLine());
            case HEADER -> "";
        };
    }

    public void refresh() {
        if (service.currentRepository().isEmpty()) {
            diffModel.setRowCount(0);
            messageLabel.setText("Open or initialize a repository to begin");
            return;
        }
        loadDiff();
    }

    private void setBusy(boolean busy) {
        refreshButton.setEnabled(!busy);
        sourceCombo.setEnabled(!busy);
        pathField.setEnabled(!busy);
        ref1Field.setEnabled(!busy);
        ref2Field.setEnabled(!busy);
        if (!busy) {
            updateRefFields();
        }
    }

    private static final class DiffRenderer extends DefaultTableCellRenderer implements TableCellRenderer {

        @Override
        public Component getTableCellRendererComponent(
                JTable table, Object value, boolean selected, boolean focused, int row, int column) {
            Component component = super.getTableCellRendererComponent(table, value, selected, focused, row, column);
            Object kindValue = table.getModel().getValueAt(row, 2);
            Color background = table.getBackground();
            if (!selected && kindValue instanceof String kind) {
                background = switch (kind) {
                    case "ADDED" -> new Color(230, 255, 230);
                    case "REMOVED" -> new Color(255, 235, 235);
                    case "HEADER" -> new Color(235, 240, 250);
                    default -> table.getBackground();
                };
            }
            component.setBackground(background);
            return component;
        }
    }
}
