package reposcope.presentation;

import reposcope.application.RepositoryListener;
import reposcope.application.RepositoryService;
import reposcope.domain.ConflictContent;
import reposcope.domain.OperationStatus;
import reposcope.domain.Repository;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

/** Rebase/cherry-pick controls and conflict resolution workspace. */
public final class OperationPanel extends JPanel {

    private final RepositoryService service;
    private final JLabel statusLabel = new JLabel("No operation in progress");
    private final JTextField upstreamField = new JTextField(18);
    private final JTextField commitField = new JTextField(18);
    private final DefaultListModel<String> conflictModel = new DefaultListModel<>();
    private final JList<String> conflictList = new JList<>(conflictModel);
    private final JTextArea workingArea = new JTextArea();
    private final JTextArea oursArea = new JTextArea();
    private final JTextArea theirsArea = new JTextArea();
    private final JLabel messageLabel = new JLabel(" ");

    private final JButton rebaseButton = new JButton("Start rebase");
    private final JButton cherryPickButton = new JButton("Start cherry-pick");
    private final JButton markResolvedButton = new JButton("Mark resolved");
    private final JButton continueButton = new JButton("Continue");
    private final JButton abortButton = new JButton("Abort");

    private final TaskSupport tasks;
    private final TaskSupport contentTasks;

    public OperationPanel(RepositoryService service) {
        super(new BorderLayout());
        this.service = service;
        this.tasks = new TaskSupport(this, messageLabel, this::refresh, this::setBusy);
        this.contentTasks = new TaskSupport(this, messageLabel, () -> { }, this::setContentBusy);

        buildLayout();
        configureTextAreas();
        wireActions();

        service.addListener(new RepositoryListener() {
            @Override
            public void repositoryChanged(Repository repository) {
                SwingUtilities.invokeLater(OperationPanel.this::refresh);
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
        commands.add(new JLabel("Rebase onto:"), c);
        c.gridx = 1;
        commands.add(upstreamField, c);
        c.gridx = 2;
        commands.add(rebaseButton, c);

        c.gridy = 1;
        c.gridx = 0;
        commands.add(new JLabel("Cherry-pick commit:"), c);
        c.gridx = 1;
        commands.add(commitField, c);
        c.gridx = 2;
        commands.add(cherryPickButton, c);

        JPanel statusBar = new JPanel(new FlowLayout(FlowLayout.LEFT));
        statusBar.add(statusLabel);
        statusBar.add(continueButton);
        statusBar.add(abortButton);

        JPanel top = new JPanel(new BorderLayout());
        top.add(commands, BorderLayout.NORTH);
        top.add(statusBar, BorderLayout.SOUTH);
        add(top, BorderLayout.NORTH);

        JPanel conflictPanel = new JPanel(new BorderLayout());
        conflictPanel.setBorder(UiTheme.titledBorder("Conflicting files"));
        conflictPanel.add(new JScrollPane(conflictList), BorderLayout.CENTER);
        conflictPanel.add(markResolvedButton, BorderLayout.SOUTH);
        add(conflictPanel, BorderLayout.WEST);

        JTabbedPane contentTabs = new JTabbedPane();
        contentTabs.addTab("Working copy (editable)", new JScrollPane(workingArea));
        contentTabs.addTab("Ours", new JScrollPane(oursArea));
        contentTabs.addTab("Theirs", new JScrollPane(theirsArea));
        add(contentTabs, BorderLayout.CENTER);

        messageLabel.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
        add(messageLabel, BorderLayout.SOUTH);
    }

    private void configureTextAreas() {
        conflictList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        conflictList.addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                String path = conflictList.getSelectedValue();
                if (path != null) {
                    contentTasks.run("Loading conflict...", () -> loadConflict(path), null);
                }
            }
        });

        for (JTextArea area : new JTextArea[]{workingArea, oursArea, theirsArea}) {
            area.setLineWrap(false);
            area.setEditable(false);
            area.setFont(new java.awt.Font(java.awt.Font.MONOSPACED, java.awt.Font.PLAIN, 12));
            area.setText("");
        }
        workingArea.setEditable(true);
    }

    private void wireActions() {
        rebaseButton.addActionListener(event -> {
            String upstream = upstreamField.getText().trim();
            if (upstream.isEmpty()) {
                messageLabel.setText("Enter an upstream branch");
                return;
            }
            tasks.run("Starting rebase...", () -> service.startRebase(upstream));
        });

        cherryPickButton.addActionListener(event -> {
            String commitId = commitField.getText().trim();
            if (commitId.isEmpty()) {
                messageLabel.setText("Enter a commit ID");
                return;
            }
            tasks.run("Starting cherry-pick...", () -> service.startCherryPick(commitId));
        });

        markResolvedButton.addActionListener(event -> {
            String path = conflictList.getSelectedValue();
            if (path == null) {
                messageLabel.setText("Select a conflicting file first");
                return;
            }
            tasks.run("Marking resolved...", () -> service.markResolved(path, workingArea.getText()));
        });

        continueButton.addActionListener(event -> tasks.run("Continuing operation...", service::continueOperation));
        abortButton.addActionListener(event -> tasks.run("Aborting operation...", service::abortOperation));
    }

    private void loadConflict(String path) {
        ConflictContent content = service.conflictContent(path);
        SwingUtilities.invokeLater(() -> {
            workingArea.setText(content.workingCopy());
            oursArea.setText(content.ours().isEmpty() ? "(stage 2 not available)" : content.ours());
            theirsArea.setText(content.theirs().isEmpty() ? "(stage 3 not available)" : content.theirs());
        });
    }

    public void refresh() {
        if (service.currentRepository().isEmpty()) {
            statusLabel.setText("No repository open");
            conflictModel.clear();
            messageLabel.setText("Open or initialize a repository to begin");
            setBusy(false);
            return;
        }

        OperationStatus status = service.operationStatus();
        statusLabel.setText(status.message());
        conflictModel.clear();
        status.conflictingFiles().forEach(conflictModel::addElement);
        messageLabel.setText(status.inProgress()
                ? "Resolve conflicts, then continue or abort"
                : "Ready");
        setBusy(false);

        if (conflictModel.isEmpty()) {
            workingArea.setText("");
            oursArea.setText("");
            theirsArea.setText("");
        }
    }

    private void setBusy(boolean busy) {
        rebaseButton.setEnabled(!busy);
        cherryPickButton.setEnabled(!busy);
        continueButton.setEnabled(!busy);
        abortButton.setEnabled(!busy);
        upstreamField.setEnabled(!busy);
        commitField.setEnabled(!busy);

        OperationStatus status = service.currentRepository().isPresent()
                ? service.operationStatus()
                : OperationStatus.idle();
        continueButton.setEnabled(!busy && status.inProgress());
        abortButton.setEnabled(!busy && status.inProgress());
        markResolvedButton.setEnabled(!busy && !conflictModel.isEmpty() && conflictList.getSelectedValue() != null);
        conflictList.setEnabled(!busy);
    }

    private void setContentBusy(boolean busy) {
        markResolvedButton.setEnabled(!busy && conflictList.getSelectedValue() != null);
        workingArea.setEditable(!busy);
    }
}
