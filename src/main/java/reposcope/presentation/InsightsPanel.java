package reposcope.presentation;

import org.jfree.chart.ChartFactory;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.plot.CategoryPlot;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.data.category.DefaultCategoryDataset;
import reposcope.application.RepositoryListener;
import reposcope.application.RepositoryService;
import reposcope.domain.AnalysisSessionSnapshot;
import reposcope.domain.CommitGraph;
import reposcope.domain.FileDiff;
import reposcope.domain.FileRelation;
import reposcope.domain.GraphRow;
import reposcope.domain.MonthlyActivity;
import reposcope.domain.ContributorActivity;
import reposcope.domain.Repository;
import reposcope.domain.RepositoryAnalytics;
import reposcope.domain.SavedReport;
import reposcope.domain.WorkspaceSnapshot;

import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Graph, dashboard, report and snapshot workspace. */
public final class InsightsPanel extends JPanel {

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT).withZone(ZoneId.systemDefault());

    private final RepositoryService service;
    private final Supplier<String> currentTab;
    private final Consumer<WorkspaceSnapshot> workspaceApplier;

    private final DefaultTableModel graphModel = Models.readOnly(
            "Graph", "Commit", "Message", "Author", "Date", "Branches");
    private final JTable graphTable = new JTable(graphModel);
    private final GraphRenderer graphRenderer = new GraphRenderer();
    private final JTextArea commitDetailArea = new JTextArea();
    private final JButton cherryPickButton = new JButton("Cherry-pick selected commit");

    private final JLabel totalCommitsLabel = valueLabel();
    private final JLabel totalBranchesLabel = valueLabel();
    private final JLabel activeBranchesLabel = valueLabel();
    private final JLabel inactiveBranchesLabel = valueLabel();
    private final JPanel chartContainer = new JPanel(new GridBagLayout());
    private final DefaultTableModel frequentFilesModel = Models.readOnly("File", "Times modified");

    private final DefaultTableModel reportModel = Models.readOnly("ID", "Title", "Type", "Created");
    private final JTable reportTable = new JTable(reportModel);
    private final JTextField reportTitleField = new JTextField(24);
    private final DefaultComboBoxModel<String> reportTypeModel = new DefaultComboBoxModel<>(
            new String[]{"Pre-merge risk", "Co-change", "Custom"});
    private final JComboBox<String> reportTypeCombo = new JComboBox<>(reportTypeModel);
    private final JTextArea reportContentArea = new JTextArea(8, 40);

    private final JTextField workspacePathField = new JTextField(34);
    private final JTextField sessionPathField = new JTextField(34);
    private final JTextArea snapshotStatusArea = new JTextArea(6, 40);

    private final JLabel messageLabel = new JLabel(" ");
    private final TaskSupport tasks;
    private final TaskSupport actionTasks;
    private List<GraphRow> graphRows = List.of();

    public InsightsPanel(
            RepositoryService service,
            Supplier<String> currentTab,
            Consumer<WorkspaceSnapshot> workspaceApplier) {
        super(new BorderLayout());
        this.service = service;
        this.currentTab = currentTab;
        this.workspaceApplier = workspaceApplier;
        this.tasks = new TaskSupport(this, messageLabel, this::refresh, this::setBusy);
        this.actionTasks = new TaskSupport(this, messageLabel, () -> { }, this::setBusy);

        buildLayout();
        configureComponents();
        wireActions();

        service.addListener(new RepositoryListener() {
            @Override
            public void repositoryChanged(Repository repository) {
                SwingUtilities.invokeLater(InsightsPanel.this::refresh);
            }
        });
        refresh();
    }

    private void buildLayout() {
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Commit graph", buildGraphPanel());
        tabs.addTab("Dashboard", buildDashboardPanel());
        tabs.addTab("Reports", buildReportsPanel());
        tabs.addTab("Snapshots", buildSnapshotsPanel());
        UiTheme.styleTabs(tabs);
        add(tabs, BorderLayout.CENTER);

        messageLabel.setFont(messageLabel.getFont().deriveFont(Font.ITALIC, 12f));
        messageLabel.setForeground(UiTheme.MUTED);
        messageLabel.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
        add(messageLabel, BorderLayout.SOUTH);
    }

    private JSplitPane buildGraphPanel() {
        graphTable.setDefaultRenderer(Object.class, graphRenderer);
        graphTable.getColumnModel().getColumn(5).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            protected void setValue(Object value) {
                super.setValue(value);
                setForeground(UiTheme.TEAL);
                setFont(getFont().deriveFont(Font.BOLD, 12f));
            }
        });
        graphTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        graphTable.setRowHeight(24);
        graphTable.getColumnModel().getColumn(0).setPreferredWidth(90);
        graphTable.getColumnModel().getColumn(2).setPreferredWidth(300);

        JPanel detailPanel = new JPanel(new BorderLayout());
        detailPanel.setBorder(UiTheme.titledBorder("Selected commit"));
        detailPanel.add(new JScrollPane(commitDetailArea), BorderLayout.CENTER);
        detailPanel.add(cherryPickButton, BorderLayout.SOUTH);
        commitDetailArea.setEditable(false);
        commitDetailArea.setLineWrap(true);
        commitDetailArea.setWrapStyleWord(true);

        JSplitPane split = new JSplitPane(
                JSplitPane.VERTICAL_SPLIT,
                Models.borderedTable("Commit history graph", graphTable),
                detailPanel);
        split.setDividerLocation(0.6);
        return split;
    }

    private JPanel buildDashboardPanel() {
        JPanel summary = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(6, 10, 6, 10);
        c.anchor = GridBagConstraints.WEST;
        addSummaryCell(summary, c, 0, 0, "Total commits", totalCommitsLabel);
        addSummaryCell(summary, c, 1, 0, "Branches", totalBranchesLabel);
        addSummaryCell(summary, c, 2, 0, "Active branches", activeBranchesLabel);
        addSummaryCell(summary, c, 3, 0, "Inactive branches", inactiveBranchesLabel);

        chartContainer.setBorder(UiTheme.titledBorder("Activity"));
        JTable frequentFilesTable = new JTable(frequentFilesModel);
        JSplitPane split = new JSplitPane(
                JSplitPane.VERTICAL_SPLIT,
                chartContainer,
                Models.borderedTable("Frequently modified files", frequentFilesTable));
        split.setDividerLocation(0.65);

        JPanel panel = new JPanel(new BorderLayout());
        panel.add(summary, BorderLayout.NORTH);
        panel.add(split, BorderLayout.CENTER);
        return panel;
    }

    private void addSummaryCell(
            JPanel panel, GridBagConstraints c, int gridX, int gridY, String title, JLabel value) {
        c.gridx = gridX;
        c.gridy = gridY;
        panel.add(new JLabel(title + ":"), c);
        c.gridy = gridY + 1;
        value.setFont(value.getFont().deriveFont(Font.BOLD, 16f));
        value.setForeground(UiTheme.TEAL);
        panel.add(value, c);
    }

    private JPanel buildReportsPanel() {
        reportTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 4, 4, 4);
        c.anchor = GridBagConstraints.WEST;
        c.gridx = 0;
        c.gridy = 0;
        form.add(new JLabel("Title:"), c);
        c.gridx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        form.add(reportTitleField, c);
        c.gridx = 2;
        c.fill = GridBagConstraints.NONE;
        c.weightx = 0;
        form.add(reportTypeCombo, c);

        c.gridx = 0;
        c.gridy = 1;
        c.gridwidth = 3;
        c.fill = GridBagConstraints.BOTH;
        c.weighty = 1;
        form.add(new JScrollPane(reportContentArea), c);
        c.weighty = 0;
        c.fill = GridBagConstraints.NONE;
        c.gridwidth = 1;

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT));
        buttons.add(new JButton("Use last analysis"));
        buttons.add(new JButton("Save report"));
        buttons.add(new JButton("View selected"));
        buttons.add(new JButton("Refresh list"));
        buttons.add(new JButton("Sync repository"));

        JPanel listPanel = Models.borderedTable("Saved analysis reports", reportTable);
        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, listPanel, form);
        split.setDividerLocation(0.35);

        JPanel panel = new JPanel(new BorderLayout());
        panel.add(buttons, BorderLayout.NORTH);
        panel.add(split, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildSnapshotsPanel() {
        JPanel workspaceRow = pathRow("Workspace file:", workspacePathField,
                new JButton("Choose..."), new JButton("Save workspace"), new JButton("Load workspace"));
        JPanel sessionRow = pathRow("Session file:", sessionPathField,
                new JButton("Choose..."), new JButton("Save session"), new JButton("Load session"));

        snapshotStatusArea.setEditable(false);
        snapshotStatusArea.setLineWrap(true);
        snapshotStatusArea.setWrapStyleWord(true);

        JPanel controls = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = 0;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(6, 6, 6, 6);
        controls.add(workspaceRow, c);
        c.gridy = 1;
        controls.add(sessionRow, c);

        JPanel panel = new JPanel(new BorderLayout());
        panel.add(controls, BorderLayout.NORTH);
        panel.add(Models.borderedTableArea("Snapshot status", snapshotStatusArea), BorderLayout.CENTER);
        return panel;
    }

    private JPanel pathRow(String label, JTextField field, JButton... buttons) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT));
        row.add(new JLabel(label));
        row.add(field);
        for (JButton button : buttons) {
            row.add(button);
        }
        return row;
    }

    private void configureComponents() {
        reportContentArea.setLineWrap(true);
        reportContentArea.setWrapStyleWord(true);
        workspacePathField.setText("reposcope-workspace.ser");
        sessionPathField.setText("reposcope-analysis-session.ser");
    }

    private void wireActions() {
        graphTable.getSelectionModel().addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                showCommitDetails();
            }
        });
        cherryPickButton.addActionListener(event -> {
            GraphRow row = selectedGraphRow();
            if (row == null) {
                messageLabel.setText("Select a commit first");
                return;
            }
            tasks.run("Cherry-picking " + row.commit().shortId() + "...",
                    () -> service.startCherryPick(row.commit().id()));
        });

        List<JButton> buttons = new ArrayList<>();
        for (Component component : getComponents()) {
            collectButtons(component, buttons);
        }
        JButton useLast = findButton(buttons, "Use last analysis");
        JButton saveReport = findButton(buttons, "Save report");
        JButton viewReport = findButton(buttons, "View selected");
        JButton refreshReports = findButton(buttons, "Refresh list");
        JButton sync = findButton(buttons, "Sync repository");
        JButton chooseWorkspace = findButton(buttons, "Choose...", 0);
        JButton chooseSession = findButton(buttons, "Choose...", 1);
        JButton saveWorkspace = findButton(buttons, "Save workspace");
        JButton loadWorkspace = findButton(buttons, "Load workspace");
        JButton saveSession = findButton(buttons, "Save session");
        JButton loadSession = findButton(buttons, "Load session");

        UiTheme.primary(cherryPickButton);
        UiTheme.primary(saveReport);
        UiTheme.primary(sync);
        UiTheme.primary(saveWorkspace);
        UiTheme.primary(saveSession);
        UiTheme.secondary(useLast);
        UiTheme.secondary(viewReport);
        UiTheme.secondary(refreshReports);
        UiTheme.secondary(chooseWorkspace);
        UiTheme.secondary(chooseSession);
        UiTheme.secondary(loadWorkspace);
        UiTheme.secondary(loadSession);

        useLast.addActionListener(event -> {
            reportContentArea.setText(service.lastAnalysisReport());
            messageLabel.setText("Loaded the last generated analysis");
        });
        saveReport.addActionListener(event -> saveReport());
        viewReport.addActionListener(event -> viewReport());
        refreshReports.addActionListener(event -> tasks.run("Loading reports...", this::refreshReports));
        sync.addActionListener(event -> tasks.run("Synchronising repository...", service::synchronizeDatabase));

        chooseWorkspace.addActionListener(event -> choosePath(workspacePathField, true));
        chooseSession.addActionListener(event -> choosePath(sessionPathField, true));
        saveWorkspace.addActionListener(event -> saveWorkspace());
        loadWorkspace.addActionListener(event -> loadWorkspace());
        saveSession.addActionListener(event -> saveSession());
        loadSession.addActionListener(event -> loadSession());
    }

    private void collectButtons(Component component, List<JButton> buttons) {
        if (component instanceof JButton button) {
            buttons.add(button);
        } else if (component instanceof JPanel panel) {
            for (Component child : panel.getComponents()) {
                collectButtons(child, buttons);
            }
        } else if (component instanceof JTabbedPane tabs) {
            for (int i = 0; i < tabs.getTabCount(); i++) {
                collectButtons(tabs.getComponentAt(i), buttons);
            }
        } else if (component instanceof JSplitPane split) {
            collectButtons(split.getLeftComponent(), buttons);
            collectButtons(split.getRightComponent(), buttons);
        } else if (component instanceof JScrollPane scroll) {
            collectButtons(scroll.getViewport().getView(), buttons);
        }
    }

    private JButton findButton(List<JButton> buttons, String text) {
        return findButton(buttons, text, 0);
    }

    private JButton findButton(List<JButton> buttons, String text, int occurrence) {
        int found = 0;
        for (JButton button : buttons) {
            if (text.equals(button.getText())) {
                if (found == occurrence) {
                    return button;
                }
                found++;
            }
        }
        throw new IllegalStateException("Button not found: " + text);
    }

    private void saveReport() {
        String title = reportTitleField.getText().trim();
        String content = reportContentArea.getText();
        if (title.isEmpty() || content.isBlank()) {
            messageLabel.setText("Enter a title and report content");
            return;
        }
        String type = (String) reportTypeCombo.getSelectedItem();
        actionTasks.run("Saving report...", () -> {
            Long id = service.saveReport(type, title, content);
            SwingUtilities.invokeLater(() -> {
                reportTitleField.setText("");
                messageLabel.setText("Saved report #" + id);
            });
        });
    }

    private void viewReport() {
        int row = reportTable.getSelectedRow();
        if (row < 0) {
            messageLabel.setText("Select a saved report first");
            return;
        }
        Long id = (Long) reportModel.getValueAt(row, 0);
        actionTasks.run("Loading report...", () -> {
            String content = service.reportContent(id);
            SwingUtilities.invokeLater(() -> reportContentArea.setText(content));
        });
    }

    private void choosePath(JTextField field, boolean save) {
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(Path.of(field.getText().isBlank() ? "snapshot.ser" : field.getText()).toFile());
        int result = save
                ? chooser.showSaveDialog(this)
                : chooser.showOpenDialog(this);
        if (result == JFileChooser.APPROVE_OPTION) {
            field.setText(chooser.getSelectedFile().toPath().toString());
        }
    }

    private void saveWorkspace() {
        Repository repository = service.currentRepository().orElse(null);
        if (repository == null) {
            messageLabel.setText("Open a repository before saving a workspace");
            return;
        }
        WorkspaceSnapshot snapshot = new WorkspaceSnapshot(
                WorkspaceSnapshot.CURRENT_VERSION,
                Instant.now(),
                repository.path().toAbsolutePath().normalize().toString(),
                currentTab.get(),
                Map.of("repositoryName", repository.name()));
        actionTasks.run("Saving workspace...", () -> {
            service.saveWorkspace(Path.of(workspacePathField.getText()), snapshot);
            SwingUtilities.invokeLater(() -> snapshotStatusArea.setText(format(snapshot)));
        });
    }

    private void loadWorkspace() {
        actionTasks.run("Loading workspace...", () -> {
            WorkspaceSnapshot snapshot = service.loadWorkspace(Path.of(workspacePathField.getText()));
            SwingUtilities.invokeLater(() -> {
                workspaceApplier.accept(snapshot);
                snapshotStatusArea.setText(format(snapshot));
                messageLabel.setText("Workspace restored: " + snapshot.currentTab());
            });
        });
    }

    private void saveSession() {
        AnalysisSessionSnapshot snapshot = service.analysisSession();
        if (snapshot == null) {
            messageLabel.setText("Generate an analysis first");
            return;
        }
        actionTasks.run("Saving analysis session...", () -> {
            service.saveAnalysisSession(Path.of(sessionPathField.getText()), snapshot);
            SwingUtilities.invokeLater(() -> snapshotStatusArea.setText(format(snapshot)));
        });
    }

    private void loadSession() {
        actionTasks.run("Loading analysis session...", () -> {
            AnalysisSessionSnapshot snapshot =
                    service.loadAnalysisSession(Path.of(sessionPathField.getText()));
            service.restoreAnalysisSession(snapshot);
            SwingUtilities.invokeLater(() -> {
                snapshotStatusArea.setText(format(snapshot));
                messageLabel.setText("Analysis session restored");
            });
        });
    }

    private String format(WorkspaceSnapshot snapshot) {
        return "Workspace snapshot\n"
                + "Saved: " + DATE_FORMAT.format(snapshot.savedAt()) + "\n"
                + "Repository: " + snapshot.repositoryPath() + "\n"
                + "Tab: " + snapshot.currentTab() + "\n";
    }

    private String format(AnalysisSessionSnapshot snapshot) {
        return "Analysis-session snapshot\n"
                + "Saved: " + DATE_FORMAT.format(snapshot.savedAt()) + "\n"
                + "Base: " + snapshot.baseBranch() + "\n"
                + "Compare: " + snapshot.compareBranch() + "\n"
                + "File: " + snapshot.selectedFile() + "\n";
    }

    private GraphRow selectedGraphRow() {
        int row = graphTable.getSelectedRow();
        return row < 0 || row >= graphRows.size() ? null : graphRows.get(row);
    }

    private void showCommitDetails() {
        GraphRow row = selectedGraphRow();
        if (row == null) {
            commitDetailArea.setText("");
            cherryPickButton.setEnabled(false);
            return;
        }
        cherryPickButton.setEnabled(true);
        StringBuilder text = new StringBuilder();
        text.append("Commit: ").append(row.commit().id()).append('\n');
        text.append("Short ID: ").append(row.commit().shortId()).append('\n');
        text.append("Message: ").append(row.commit().message()).append('\n');
        text.append("Author: ").append(row.commit().author()).append('\n');
        text.append("Date: ").append(DATE_FORMAT.format(row.commit().committedAt())).append('\n');
        text.append("Parents: ").append(String.join(", ", row.commit().parentIds())).append('\n');
        text.append("Branches: ").append(row.branchNames().isEmpty()
                ? "(none)" : String.join(", ", row.branchNames())).append('\n');
        text.append("Merge commit: ").append(row.merge() ? "Yes" : "No").append('\n');

        List<String> files = service.commitDiff(row.commit().id(), "").stream()
                .map(FileDiff::path)
                .toList();
        text.append("Changed files:\n");
        if (files.isEmpty()) {
            text.append("  (none)\n");
        } else {
            files.forEach(file -> text.append("  ").append(file).append('\n'));
        }
        commitDetailArea.setText(text.toString());
    }

    public void refresh() {
        if (service.currentRepository().isEmpty()) {
            clearAll();
            return;
        }
        refreshGraph();
        refreshDashboard();
        refreshReports();
        setBusy(false);
        messageLabel.setText("Insights ready");
    }

    private void clearAll() {
        graphModel.setRowCount(0);
        graphRows = List.of();
        graphRenderer.setRows(graphRows);
        commitDetailArea.setText("");
        reportModel.setRowCount(0);
        frequentFilesModel.setRowCount(0);
        chartContainer.removeAll();
        totalCommitsLabel.setText("-");
        totalBranchesLabel.setText("-");
        activeBranchesLabel.setText("-");
        inactiveBranchesLabel.setText("-");
        messageLabel.setText("Open or initialize a repository to begin");
        setBusy(false);
    }

    private void refreshGraph() {
        CommitGraph graph = service.commitGraph(300);
        graphRows = graph.rows();
        graphRenderer.setRows(graphRows);
        graphModel.setRowCount(0);
        for (GraphRow row : graphRows) {
            graphModel.addRow(new Object[]{
                    "",
                    row.commit().shortId(),
                    row.commit().message(),
                    row.commit().author(),
                    DATE_FORMAT.format(row.commit().committedAt()),
                    String.join(", ", row.branchNames())
            });
        }
        if (!graphRows.isEmpty()) {
            graphTable.setRowSelectionInterval(0, 0);
        }
        showCommitDetails();
    }

    private void refreshDashboard() {
        RepositoryAnalytics analytics = service.analytics(30);
        totalCommitsLabel.setText(String.valueOf(analytics.totalCommits()));
        totalBranchesLabel.setText(String.valueOf(analytics.totalBranches()));
        activeBranchesLabel.setText(String.valueOf(analytics.activeBranches()));
        inactiveBranchesLabel.setText(String.valueOf(analytics.inactiveBranches()));

        frequentFilesModel.setRowCount(0);
        for (FileRelation file : analytics.frequentFiles()) {
            frequentFilesModel.addRow(new Object[]{file.file(), file.coChangeCount()});
        }

        chartContainer.removeAll();
        chartContainer.add(chartPanel("Commits by month", "Commits", monthlyDataset(analytics.monthlyActivity())));
        chartContainer.add(chartPanel("Commits by contributor", "Commits", contributorDataset(analytics.contributors())));
        chartContainer.revalidate();
        chartContainer.repaint();
    }

    private ChartPanel chartPanel(String title, String axisLabel, DefaultCategoryDataset dataset) {
        JFreeChart chart = ChartFactory.createBarChart(
                title, "", axisLabel, dataset, PlotOrientation.VERTICAL, false, true, false);
        chart.setBackgroundPaint(UiTheme.SURFACE);
        if (chart.getTitle() != null) {
            chart.getTitle().setPaint(UiTheme.NAVY);
        }
        CategoryPlot plot = chart.getCategoryPlot();
        plot.setBackgroundPaint(UiTheme.SURFACE);
        plot.setOutlinePaint(UiTheme.BORDER);
        plot.setDomainGridlinePaint(UiTheme.BORDER);
        plot.setRangeGridlinePaint(UiTheme.BORDER);
        plot.getRenderer().setSeriesPaint(0, UiTheme.TEAL);

        ChartPanel panel = new ChartPanel(chart);
        panel.setBackground(UiTheme.SURFACE);
        panel.setPreferredSize(new Dimension(420, 260));
        return panel;
    }

    private DefaultCategoryDataset monthlyDataset(List<MonthlyActivity> activity) {
        DefaultCategoryDataset dataset = new DefaultCategoryDataset();
        for (MonthlyActivity month : activity) {
            dataset.addValue(month.commits(), "Commits", month.month());
        }
        return dataset;
    }

    private DefaultCategoryDataset contributorDataset(List<ContributorActivity> contributors) {
        DefaultCategoryDataset dataset = new DefaultCategoryDataset();
        for (ContributorActivity contributor : contributors) {
            dataset.addValue(contributor.commits(), "Commits", contributor.author());
        }
        return dataset;
    }

    private void refreshReports() {
        try {
            List<SavedReport> reports = service.savedReports();
            reportModel.setRowCount(0);
            for (SavedReport report : reports) {
                reportModel.addRow(new Object[]{
                        report.id(), report.title(), report.reportType(), DATE_FORMAT.format(report.createdAt())});
            }
        } catch (RuntimeException e) {
            messageLabel.setText("Reports unavailable: " + e.getMessage());
        }
    }

    private void setBusy(boolean busy) {
        cherryPickButton.setEnabled(!busy && selectedGraphRow() != null);
    }

    private static JLabel valueLabel() {
        return new JLabel("-");
    }

    private static final class GraphRenderer extends JPanel implements TableCellRenderer {

        private static final int LANE_WIDTH = 22;
        private List<GraphRow> rows = List.of();
        private int currentRow;

        private void setRows(List<GraphRow> rows) {
            this.rows = rows;
        }

        @Override
        public Component getTableCellRendererComponent(
                JTable table, Object value, boolean selected, boolean focused, int row, int column) {
            currentRow = row;
            setBackground(selected
                    ? table.getSelectionBackground()
                    : table.getBackground());
            setForeground(table.getForeground());
            setOpaque(true);
            return this;
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(LANE_WIDTH * 4, 24);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (currentRow < 0 || currentRow >= rows.size()) {
                return;
            }
            GraphRow current = rows.get(currentRow);
            int height = getHeight();
            int centerY = height / 2;

            g.setColor(UiTheme.BORDER);
            for (GraphRow row : rows) {
                int x = laneX(row.lane());
                g.drawLine(x, 0, x, height);
            }

            g.setColor(UiTheme.BLUE);
            for (int parentLane : current.parentLanes()) {
                if (parentLane != current.lane()) {
                    g.drawLine(laneX(current.lane()), centerY, laneX(parentLane), height);
                }
            }

            int x = laneX(current.lane());
            g.setColor(current.merge() ? UiTheme.AMBER : UiTheme.TEAL);
            g.fillOval(x - 6, centerY - 6, 12, 12);
            g.setColor(Color.WHITE);
            g.drawOval(x - 6, centerY - 6, 12, 12);
        }

        private int laneX(int lane) {
            return 14 + lane * LANE_WIDTH;
        }
    }
}
