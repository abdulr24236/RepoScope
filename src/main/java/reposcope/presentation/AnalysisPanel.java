package reposcope.presentation;

import reposcope.application.RepositoryListener;
import reposcope.application.RepositoryService;
import reposcope.domain.AnalysisSessionSnapshot;
import reposcope.domain.Branch;
import reposcope.domain.CleanupCandidate;
import reposcope.domain.CoChangeResult;
import reposcope.domain.FileRelation;
import reposcope.domain.Repository;
import reposcope.domain.RiskReport;

import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.List;

/** Read-only repository analysis workspace: risk, cleanup and co-change. */
public final class AnalysisPanel extends JPanel {

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withZone(ZoneId.systemDefault());

    private final RepositoryService service;
    private final DefaultComboBoxModel<String> baseModel = new DefaultComboBoxModel<>();
    private final DefaultComboBoxModel<String> compareModel = new DefaultComboBoxModel<>();
    private final DefaultComboBoxModel<String> fileModel = new DefaultComboBoxModel<>();
    private final JComboBox<String> baseCombo = new JComboBox<>(baseModel);
    private final JComboBox<String> compareCombo = new JComboBox<>(compareModel);
    private final JComboBox<String> fileCombo = new JComboBox<>(fileModel);
    private final JTextArea riskArea = new JTextArea();
    private final DefaultTableModel cleanupModel = Models.readOnly(
            "Branch", "Merged", "Unique commits", "Last activity", "Recommend", "Reason");
    private final JTable cleanupTable = new JTable(cleanupModel);
    private final DefaultTableModel coChangeModel = Models.readOnly("Related file", "Times changed together");
    private final JTable coChangeTable = new JTable(coChangeModel);
    private final JLabel analysisSummary = new JLabel(" ");
    private final JLabel messageLabel = new JLabel(" ");

    private final JButton analyzeRiskButton = new JButton("Assess risk");
    private final JButton refreshCleanupButton = new JButton("Refresh advice");
    private final JButton analyzeCoChangeButton = new JButton("Find co-changes");

    private final TaskSupport tasks;
    private final TaskSupport analysisTasks;

    public AnalysisPanel(RepositoryService service) {
        super(new BorderLayout());
        this.service = service;
        this.tasks = new TaskSupport(this, messageLabel, this::refresh, this::setBusy);
        this.analysisTasks = new TaskSupport(this, messageLabel, () -> { }, this::setBusy);

        buildLayout();
        configureComponents();
        wireActions();

        service.addListener(new RepositoryListener() {
            @Override
            public void repositoryChanged(Repository repository) {
                SwingUtilities.invokeLater(AnalysisPanel.this::refresh);
            }
        });
        refresh();
    }

    private void buildLayout() {
        JTabbedPane analysisTabs = new JTabbedPane();
        analysisTabs.addTab("Merge risk", buildRiskPanel());
        analysisTabs.addTab("Cleanup", buildCleanupPanel());
        analysisTabs.addTab("Co-change", buildCoChangePanel());
        add(analysisTabs, BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout());
        footer.add(analysisSummary, BorderLayout.NORTH);
        footer.add(messageLabel, BorderLayout.SOUTH);
        messageLabel.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
        add(footer, BorderLayout.SOUTH);
    }

    private JPanel buildRiskPanel() {
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT));
        controls.add(new JLabel("Base:"));
        controls.add(baseCombo);
        controls.add(new JLabel("Compare:"));
        controls.add(compareCombo);
        controls.add(analyzeRiskButton);

        riskArea.setEditable(false);
        riskArea.setLineWrap(true);
        riskArea.setWrapStyleWord(true);
        riskArea.setFont(new java.awt.Font(java.awt.Font.MONOSPACED, java.awt.Font.PLAIN, 12));

        JPanel panel = new JPanel(new BorderLayout());
        panel.add(controls, BorderLayout.NORTH);
        panel.add(new JScrollPane(riskArea), BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildCleanupPanel() {
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT));
        controls.add(refreshCleanupButton);
        controls.add(new JLabel("Advice only - deletion is always a separate explicit action in the Branches tab"));

        JPanel panel = new JPanel(new BorderLayout());
        panel.add(controls, BorderLayout.NORTH);
        panel.add(Models.borderedTable("Local branch cleanup candidates", cleanupTable), BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildCoChangePanel() {
        JPanel controls = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 4, 4, 4);
        c.anchor = GridBagConstraints.WEST;
        c.gridx = 0;
        c.gridy = 0;
        controls.add(new JLabel("File:"), c);
        c.gridx = 1;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        controls.add(fileCombo, c);
        c.gridx = 2;
        c.weightx = 0;
        c.fill = GridBagConstraints.NONE;
        controls.add(analyzeCoChangeButton, c);

        JPanel panel = new JPanel(new BorderLayout());
        panel.add(controls, BorderLayout.NORTH);
        panel.add(Models.borderedTable("Files that change together", coChangeTable), BorderLayout.CENTER);
        return panel;
    }

    private void configureComponents() {
        fileCombo.setEditable(true);
        cleanupTable.setDefaultRenderer(Object.class, new RecommendationRenderer());
    }

    private void wireActions() {
        analyzeRiskButton.addActionListener(event -> {
            String base = (String) baseCombo.getSelectedItem();
            String compare = (String) compareCombo.getSelectedItem();
            if (base == null || compare == null || base.equals(compare)) {
                messageLabel.setText("Select two different branches");
                return;
            }
            analysisTasks.run("Assessing merge risk...", () -> {
                RiskReport report = service.assessMergeRisk(base, compare);
                String text = format(report);
                SwingUtilities.invokeLater(() -> {
                    riskArea.setText(text);
                    service.setLastAnalysisReport(text);
                    captureSession();
                });
            });
        });

        refreshCleanupButton.addActionListener(event -> analysisTasks.run("Building cleanup advice...", () -> {
            List<CleanupCandidate> candidates = service.cleanupCandidates();
            SwingUtilities.invokeLater(() -> {
                showCleanup(candidates);
                service.setLastAnalysisReport(tableText(cleanupModel));
                captureSession();
            });
        }));

        analyzeCoChangeButton.addActionListener(event -> {
            String file = (String) fileCombo.getSelectedItem();
            if (file == null || file.isBlank()) {
                messageLabel.setText("Choose or enter a file");
                return;
            }
            analysisTasks.run("Analysing co-changes...", () -> {
                CoChangeResult result = service.coChanges(file, 25);
                SwingUtilities.invokeLater(() -> {
                    showCoChanges(result);
                    service.setLastAnalysisReport(tableText(coChangeModel));
                    captureSession();
                });
            });
        });
    }

    private String format(RiskReport report) {
        StringBuilder text = new StringBuilder();
        text.append("Risk: ").append(report.riskLevel()).append('\n');
        text.append("Base: ").append(report.base()).append('\n');
        text.append("Compare: ").append(report.compare()).append('\n');
        text.append("Merge base: ").append(report.commonAncestor()).append("\n\n");

        appendFiles(text, "Changed in base", report.changedInBase());
        text.append('\n');
        appendFiles(text, "Changed in compare", report.changedInCompare());
        text.append('\n');
        appendFiles(text, "Changed on both sides", report.overlappingFiles());
        text.append('\n');
        appendFiles(text, "Potential conflicts", report.potentialConflicts());
        text.append('\n');
        appendFiles(text, "Review first", report.reviewFiles());
        text.append('\n');
        text.append("Assessment: ").append(report.rationale()).append('\n');
        text.append('\n');
        text.append("This is a read-only estimate. It never performs a merge or changes files.");
        return text.toString();
    }

    private void appendFiles(StringBuilder text, String heading, List<String> files) {
        text.append(heading).append(" (").append(files.size()).append("):\n");
        if (files.isEmpty()) {
            text.append("  (none)\n");
            return;
        }
        files.stream().limit(30).forEach(file -> text.append("  ").append(file).append('\n'));
        if (files.size() > 30) {
            text.append("  ... and ").append(files.size() - 30).append(" more\n");
        }
    }

    private void showCleanup(List<CleanupCandidate> candidates) {
        cleanupModel.setRowCount(0);
        for (CleanupCandidate candidate : candidates) {
            cleanupModel.addRow(new Object[]{
                    candidate.branch(),
                    candidate.merged() ? "Yes" : "No",
                    candidate.uniqueCommits(),
                    candidate.lastActivity() == null ? "-" : DATE_FORMAT.format(candidate.lastActivity()),
                    candidate.recommendDelete() ? "Yes" : "No",
                    candidate.reason()
            });
        }
        analysisSummary.setText(candidates.size() + " branch(es) evaluated");
    }

    private void showCoChanges(CoChangeResult result) {
        coChangeModel.setRowCount(0);
        for (FileRelation relation : result.relatedFiles()) {
            coChangeModel.addRow(new Object[]{relation.file(), relation.coChangeCount()});
        }
        analysisSummary.setText(result.commitsAnalyzed()
                + " commit(s) touched " + result.selectedFile()
                + "; " + result.relatedFiles().size() + " related file(s)");
    }

    public void refresh() {
        if (service.currentRepository().isEmpty()) {
            baseModel.removeAllElements();
            compareModel.removeAllElements();
            fileModel.removeAllElements();
            riskArea.setText("");
            cleanupModel.setRowCount(0);
            coChangeModel.setRowCount(0);
            analysisSummary.setText("Open or initialize a repository to begin");
            setBusy(false);
            return;
        }

        List<Branch> branches = service.branches();
        String previousBase = (String) baseCombo.getSelectedItem();
        String previousCompare = (String) compareCombo.getSelectedItem();

        baseModel.removeAllElements();
        compareModel.removeAllElements();
        for (Branch branch : branches) {
            baseModel.addElement(branch.name());
            compareModel.addElement(branch.name());
        }

        String currentBranch = branches.stream()
                .filter(Branch::current)
                .map(Branch::name)
                .findFirst()
                .orElse(null);
        selectValue(baseCombo, previousBase != null ? previousBase : currentBranch);
        String compareChoice = previousCompare != null
                ? previousCompare
                : branches.stream().map(Branch::name)
                        .filter(name -> !name.equals(baseCombo.getSelectedItem()))
                        .findFirst().orElse(null);
        selectValue(compareCombo, compareChoice);

        String previousFile = (String) fileCombo.getSelectedItem();
        fileModel.removeAllElements();
        service.knownFiles().forEach(fileModel::addElement);
        selectValue(fileCombo, previousFile);

        applyRestoredSession();

        setBusy(false);
        analysisSummary.setText("Analysis tools are ready");
    }

    private void selectValue(JComboBox<String> combo, String value) {
        if (value != null) {
            for (int i = 0; i < combo.getItemCount(); i++) {
                if (value.equals(combo.getItemAt(i))) {
                    combo.setSelectedIndex(i);
                    return;
                }
            }
            if (combo.isEditable()) {
                combo.setSelectedItem(value);
                return;
            }
        }
        if (combo.getItemCount() > 0) {
            combo.setSelectedIndex(0);
        }
    }

    private void applyRestoredSession() {
        AnalysisSessionSnapshot session = service.analysisSession();
        if (session == null) {
            return;
        }
        selectValue(baseCombo, session.baseBranch());
        selectValue(compareCombo, session.compareBranch());
        selectValue(fileCombo, session.selectedFile());
        riskArea.setText(session.riskReport() == null ? "" : session.riskReport());
        fillTable(cleanupModel, session.cleanupReport(), cleanupModel.getColumnCount());
        fillTable(coChangeModel, session.coChangeReport(), coChangeModel.getColumnCount());
        analysisSummary.setText("Restored analysis session from "
                + java.time.format.DateTimeFormatter.ofLocalizedDateTime(java.time.format.FormatStyle.SHORT)
                        .withZone(java.time.ZoneId.systemDefault()).format(session.savedAt()));
    }

    private void captureSession() {
        service.captureAnalysisSession(new AnalysisSessionSnapshot(
                AnalysisSessionSnapshot.CURRENT_VERSION,
                Instant.now(),
                valueOf(baseCombo.getSelectedItem()),
                valueOf(compareCombo.getSelectedItem()),
                valueOf(fileCombo.getSelectedItem()),
                riskArea.getText(),
                tableText(cleanupModel),
                tableText(coChangeModel)));
    }

    private String valueOf(Object value) {
        return value == null ? "" : value.toString();
    }

    private String tableText(DefaultTableModel model) {
        StringBuilder text = new StringBuilder();
        for (int column = 0; column < model.getColumnCount(); column++) {
            if (column > 0) {
                text.append('\t');
            }
            text.append(model.getColumnName(column));
        }
        text.append('\n');
        for (int row = 0; row < model.getRowCount(); row++) {
            for (int column = 0; column < model.getColumnCount(); column++) {
                if (column > 0) {
                    text.append('\t');
                }
                Object value = model.getValueAt(row, column);
                text.append(value == null ? "" : value.toString().replace('\t', ' '));
            }
            text.append('\n');
        }
        return text.toString();
    }

    private void fillTable(DefaultTableModel model, String text, int columnCount) {
        model.setRowCount(0);
        if (text == null || text.isBlank()) {
            return;
        }
        String[] lines = text.split("\\R");
        for (int i = 1; i < lines.length; i++) {
            if (lines[i].isBlank()) {
                continue;
            }
            String[] fields = lines[i].split("\\t", -1);
            Object[] row = new Object[columnCount];
            for (int column = 0; column < columnCount; column++) {
                row[column] = column < fields.length ? fields[column] : "";
            }
            model.addRow(row);
        }
    }

    private void setBusy(boolean busy) {
        analyzeRiskButton.setEnabled(!busy);
        refreshCleanupButton.setEnabled(!busy);
        analyzeCoChangeButton.setEnabled(!busy);
        baseCombo.setEnabled(!busy);
        compareCombo.setEnabled(!busy);
        fileCombo.setEnabled(!busy);
    }

    private static final class RecommendationRenderer extends javax.swing.table.DefaultTableCellRenderer {

        @Override
        public Component getTableCellRendererComponent(
                JTable table, Object value, boolean selected, boolean focused, int row, int column) {
            Component component = super.getTableCellRendererComponent(
                    table, value, selected, focused, row, column);
            if (!selected && column == 4 && "Yes".equals(value)) {
                component.setForeground(new Color(0, 120, 0));
            } else if (!selected) {
                component.setForeground(table.getForeground());
            }
            return component;
        }
    }
}
