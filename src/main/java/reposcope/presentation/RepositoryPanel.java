package reposcope.presentation;

import reposcope.application.RepositoryListener;
import reposcope.application.RepositoryService;
import reposcope.domain.Commit;
import reposcope.domain.FileChange;
import reposcope.domain.Repository;
import reposcope.domain.RepositoryStatus;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.List;

/** Status, staging, commit and history view. */
public final class RepositoryPanel extends JPanel {

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT).withZone(ZoneId.systemDefault());

    private final RepositoryService service;
    private final DefaultTableModel statusModel = Models.readOnly("Path", "Type", "Staged");
    private final DefaultTableModel historyModel = Models.readOnly("Short ID", "Author", "Date", "Message");
    private final JTable statusTable = new JTable(statusModel);
    private final JTable historyTable = new JTable(historyModel);
    private final JTextField commitMessageField = new JTextField(30);
    private final JLabel messageLabel = new JLabel(" ");

    private final JButton stageButton = new JButton("Stage selected");
    private final JButton unstageButton = new JButton("Unstage selected");
    private final JButton commitButton = new JButton("Commit");
    private final TaskSupport tasks;

    public RepositoryPanel(RepositoryService service) {
        super(new BorderLayout());
        this.service = service;
        this.tasks = new TaskSupport(this, messageLabel, this::refresh, this::setBusy);

        buildLayout();
        statusTable.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        historyTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        wireActions();

        service.addListener(new RepositoryListener() {
            @Override
            public void repositoryChanged(Repository repository) {
                SwingUtilities.invokeLater(RepositoryPanel.this::refresh);
            }
        });
        refresh();
    }

    private void buildLayout() {
        JPanel statusPanel = Models.borderedTable("Working tree and index", statusTable);
        JPanel historyPanel = Models.borderedTable("Commit history", historyTable);
        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, statusPanel, historyPanel);
        split.setDividerLocation(0.45);
        add(split, BorderLayout.CENTER);

        JPanel actions = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 4, 4, 4);
        c.anchor = GridBagConstraints.WEST;
        c.gridy = 0;
        c.gridx = 0;
        actions.add(new JLabel("Commit message:"), c);
        c.gridx = 1;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        actions.add(commitMessageField, c);
        c.gridx = 2;
        c.weightx = 0;
        c.fill = GridBagConstraints.NONE;
        actions.add(commitButton, c);

        c.gridy = 1;
        c.gridx = 1;
        actions.add(stageButton, c);
        c.gridx = 2;
        actions.add(unstageButton, c);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(actions, BorderLayout.NORTH);
        bottom.add(messageLabel, BorderLayout.SOUTH);
        messageLabel.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
        add(bottom, BorderLayout.SOUTH);
    }

    private void wireActions() {
        stageButton.addActionListener(event -> changeStaging(true));
        unstageButton.addActionListener(event -> changeStaging(false));
        commitButton.addActionListener(event -> createCommit());
    }

    private void changeStaging(boolean stage) {
        List<String> paths = selectedPaths();
        if (paths.isEmpty()) {
            messageLabel.setText("Select at least one file in the status table");
            return;
        }
        tasks.run(stage ? "Staging..." : "Unstaging...", () -> {
            if (stage) {
                service.stage(paths);
            } else {
                service.unstage(paths);
            }
        });
    }

    private void createCommit() {
        String message = commitMessageField.getText().trim();
        if (message.isEmpty()) {
            messageLabel.setText("Enter a commit message first");
            return;
        }
        tasks.run("Creating commit...", () -> service.commit(message), () -> commitMessageField.setText(""));
    }

    private List<String> selectedPaths() {
        List<String> paths = new ArrayList<>();
        for (int row : statusTable.getSelectedRows()) {
            Object value = statusModel.getValueAt(row, 0);
            if (value != null) {
                paths.add(value.toString());
            }
        }
        return paths;
    }

    public void refresh() {
        if (service.currentRepository().isEmpty()) {
            statusModel.setRowCount(0);
            historyModel.setRowCount(0);
            messageLabel.setText("Open or initialize a repository to begin");
            return;
        }

        RepositoryStatus status = service.status();
        statusModel.setRowCount(0);
        for (FileChange change : status.changes()) {
            statusModel.addRow(new Object[]{change.path(), displayType(change), change.staged() ? "Yes" : "No"});
        }

        historyModel.setRowCount(0);
        for (Commit commit : service.history(50)) {
            historyModel.addRow(new Object[]{
                    commit.shortId(),
                    commit.author(),
                    DATE_FORMAT.format(commit.committedAt()),
                    commit.message()
            });
        }
        messageLabel.setText("On branch " + status.currentBranch()
                + " - " + status.changes().size() + " change(s)");
    }

    private String displayType(FileChange change) {
        String type = switch (change.type()) {
            case ADDED -> "Added";
            case MODIFIED -> "Modified";
            case DELETED -> "Deleted";
            case UNTRACKED -> "Untracked";
            case CONFLICTING -> "Conflict";
        };
        return change.staged() ? type + " (staged)" : type;
    }

    private void setBusy(boolean busy) {
        stageButton.setEnabled(!busy);
        unstageButton.setEnabled(!busy);
        commitButton.setEnabled(!busy);
        commitMessageField.setEnabled(!busy);
    }
}
