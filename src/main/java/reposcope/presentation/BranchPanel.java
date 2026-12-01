package reposcope.presentation;

import reposcope.application.RepositoryListener;
import reposcope.application.RepositoryService;
import reposcope.domain.Branch;
import reposcope.domain.BranchComparison;
import reposcope.domain.Commit;
import reposcope.domain.Repository;

import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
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
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;

/** Branch list, branch commands and ahead/behind comparison. */
public final class BranchPanel extends JPanel {

    private final RepositoryService service;
    private final DefaultTableModel branchModel = Models.readOnly("Branch", "Current", "Commit", "Merged");
    private final JTable branchTable = new JTable(branchModel);
    private final DefaultComboBoxModel<String> baseModel = new DefaultComboBoxModel<>();
    private final DefaultComboBoxModel<String> compareModel = new DefaultComboBoxModel<>();
    private final JComboBox<String> baseCombo = new JComboBox<>(baseModel);
    private final JComboBox<String> compareCombo = new JComboBox<>(compareModel);
    private final JTextField nameField = new JTextField(18);
    private final JTextArea comparisonArea = new JTextArea(8, 40);
    private final JLabel messageLabel = new JLabel(" ");

    private final JButton createButton = new JButton("Create");
    private final JButton switchButton = new JButton("Switch");
    private final JButton renameButton = new JButton("Rename");
    private final JButton deleteButton = new JButton("Delete");
    private final JButton compareButton = new JButton("Compare");

    private final TaskSupport tasks;

    public BranchPanel(RepositoryService service) {
        super(new BorderLayout());
        this.service = service;
        this.tasks = new TaskSupport(this, messageLabel, this::refresh, this::setBusy);

        buildLayout();
        branchTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        comparisonArea.setEditable(false);
        comparisonArea.setLineWrap(true);
        comparisonArea.setWrapStyleWord(true);
        wireActions();

        service.addListener(new RepositoryListener() {
            @Override
            public void repositoryChanged(Repository repository) {
                SwingUtilities.invokeLater(BranchPanel.this::refresh);
            }
        });
        refresh();
    }

    private void buildLayout() {
        JPanel commands = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 4, 4, 4);
        c.anchor = GridBagConstraints.WEST;

        c.gridx = 0;
        c.gridy = 0;
        commands.add(new JLabel("New branch:"), c);
        c.gridx = 1;
        commands.add(nameField, c);
        c.gridx = 2;
        commands.add(createButton, c);

        c.gridx = 0;
        c.gridy = 1;
        commands.add(new JLabel("Selected branch:"), c);
        c.gridx = 1;
        commands.add(switchButton, c);
        c.gridx = 2;
        commands.add(renameButton, c);
        c.gridx = 3;
        commands.add(deleteButton, c);

        JPanel compareControls = new JPanel(new FlowLayout(FlowLayout.LEFT));
        compareControls.add(new JLabel("Base:"));
        compareControls.add(baseCombo);
        compareControls.add(new JLabel("Compare:"));
        compareControls.add(compareCombo);
        compareControls.add(compareButton);

        JPanel top = new JPanel(new BorderLayout());
        top.add(commands, BorderLayout.NORTH);
        top.add(compareControls, BorderLayout.SOUTH);
        add(top, BorderLayout.NORTH);

        add(Models.borderedTable("Local branches", branchTable), BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setBorder(UiTheme.titledBorder("Comparison"));
        bottom.add(new JScrollPane(comparisonArea), BorderLayout.CENTER);
        bottom.add(messageLabel, BorderLayout.SOUTH);
        messageLabel.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
        add(bottom, BorderLayout.SOUTH);
    }

    private void wireActions() {
        createButton.addActionListener(event -> createBranch());
        switchButton.addActionListener(event -> switchBranch());
        renameButton.addActionListener(event -> renameBranch());
        deleteButton.addActionListener(event -> deleteBranch());
        compareButton.addActionListener(event -> compareBranches());
    }

    private void createBranch() {
        String name = nameField.getText().trim();
        if (name.isEmpty()) {
            messageLabel.setText("Enter a branch name");
            return;
        }
        tasks.run("Creating branch...", () -> service.createBranch(name), () -> nameField.setText(""));
    }

    private void switchBranch() {
        String name = selectedBranch();
        if (name == null) {
            return;
        }
        tasks.run("Switching branch...", () -> service.switchBranch(name));
    }

    private void renameBranch() {
        String oldName = selectedBranch();
        if (oldName == null) {
            return;
        }
        String newName = JOptionPane.showInputDialog(
                this, "New name for " + oldName + ":", "Rename branch", JOptionPane.QUESTION_MESSAGE);
        if (newName == null || newName.isBlank()) {
            return;
        }
        tasks.run("Renaming branch...", () -> service.renameBranch(oldName, newName.strip()));
    }

    private void deleteBranch() {
        String name = selectedBranch();
        if (name == null) {
            return;
        }
        int answer = JOptionPane.showConfirmDialog(
                this,
                "Delete local branch '" + name + "'?",
                "Delete branch",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE);
        if (answer != JOptionPane.YES_OPTION) {
            return;
        }
        tasks.run("Deleting branch...", () -> service.deleteBranch(name));
    }

    private void compareBranches() {
        String base = (String) baseCombo.getSelectedItem();
        String compare = (String) compareCombo.getSelectedItem();
        if (base == null || compare == null || base.equals(compare)) {
            messageLabel.setText("Select two different branches");
            return;
        }
        tasks.run("Comparing branches...", () -> {
            BranchComparison result = service.compareBranches(base, compare);
            SwingUtilities.invokeLater(() -> comparisonArea.setText(format(result)));
        });
    }

    private String format(BranchComparison result) {
        StringBuilder text = new StringBuilder();
        text.append(result.base()).append(" compared to ").append(result.compare()).append('\n');
        text.append("Behind: ").append(result.behind()).append("   Ahead: ").append(result.ahead()).append("\n\n");
        text.append("Only in ").append(result.base()).append(":\n");
        appendCommits(text, result.onlyInBase());
        text.append('\n');
        text.append("Only in ").append(result.compare()).append(":\n");
        appendCommits(text, result.onlyInCompare());
        return text.toString();
    }

    private void appendCommits(StringBuilder text, List<Commit> commits) {
        if (commits.isEmpty()) {
            text.append("  (none)\n");
            return;
        }
        commits.forEach(commit -> text.append("  ")
                .append(commit.shortId())
                .append("  ")
                .append(commit.message())
                .append('\n'));
    }

    private String selectedBranch() {
        int row = branchTable.getSelectedRow();
        if (row < 0) {
            messageLabel.setText("Select a branch first");
            return null;
        }
        return (String) branchModel.getValueAt(row, 0);
    }

    public void refresh() {
        if (service.currentRepository().isEmpty()) {
            branchModel.setRowCount(0);
            baseModel.removeAllElements();
            compareModel.removeAllElements();
            comparisonArea.setText("");
            messageLabel.setText("Open or initialize a repository to begin");
            return;
        }

        List<Branch> branches = service.branches();
        branchModel.setRowCount(0);
        for (Branch branch : branches) {
            branchModel.addRow(new Object[]{
                    branch.name(),
                    branch.current() ? "Yes" : "",
                    branch.commitId(),
                    branch.merged() ? "Yes" : "No"
            });
        }

        String previousBase = (String) baseCombo.getSelectedItem();
        String previousCompare = (String) compareCombo.getSelectedItem();
        baseModel.removeAllElements();
        compareModel.removeAllElements();
        List<String> names = new ArrayList<>();
        branches.forEach(branch -> names.add(branch.name()));
        names.forEach(name -> {
            baseModel.addElement(name);
            compareModel.addElement(name);
        });
        selectIfPresent(baseCombo, previousBase);
        selectIfPresent(compareCombo, previousCompare);

        messageLabel.setText(branches.size() + " local branch(es)");
    }

    private void selectIfPresent(JComboBox<String> combo, String value) {
        if (value != null) {
            for (int i = 0; i < combo.getItemCount(); i++) {
                if (value.equals(combo.getItemAt(i))) {
                    combo.setSelectedIndex(i);
                    return;
                }
            }
        }
        if (combo.getItemCount() > 0) {
            combo.setSelectedIndex(0);
        }
    }

    private void setBusy(boolean busy) {
        createButton.setEnabled(!busy);
        switchButton.setEnabled(!busy);
        renameButton.setEnabled(!busy);
        deleteButton.setEnabled(!busy);
        compareButton.setEnabled(!busy);
        nameField.setEnabled(!busy);
        baseCombo.setEnabled(!busy);
        compareCombo.setEnabled(!busy);
    }
}
