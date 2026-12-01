package reposcope.presentation;

import reposcope.application.RepositoryListener;
import reposcope.application.RepositoryService;
import reposcope.domain.Repository;
import reposcope.domain.WorkspaceSnapshot;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.JToolBar;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.nio.file.Path;
import java.util.List;

/** Main window that hosts the RepoScope workspaces. */
public final class MainFrame extends JFrame {

    private final RepositoryService service = new RepositoryService();
    private final JLabel repositoryLabel = new JLabel("No repository open");
    private final JLabel messageLabel = new JLabel(" ");
    private final JButton openButton = new JButton("Open repository");
    private final JButton initButton = new JButton("Initialize repository");
    private final JButton refreshButton = new JButton("Refresh");

    private final List<Runnable> refreshers;
    private final TaskSupport tasks;
    private JTabbedPane tabs;

    public MainFrame() {
        super("RepoScope");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1000, 680));
        setSize(1200, 780);
        setLocationRelativeTo(null);

        RepositoryPanel repositoryPanel = new RepositoryPanel(service);
        BranchPanel branchPanel = new BranchPanel(service);
        DiffPanel diffPanel = new DiffPanel(service);
        OperationPanel operationPanel = new OperationPanel(service);
        AnalysisPanel analysisPanel = new AnalysisPanel(service);
        InsightsPanel insightsPanel = new InsightsPanel(
                service,
                () -> tabs.getTitleAt(tabs.getSelectedIndex()),
                this::applyWorkspace);
        refreshers = List.of(
                repositoryPanel::refresh,
                branchPanel::refresh,
                diffPanel::refresh,
                operationPanel::refresh,
                analysisPanel::refresh,
                insightsPanel::refresh);

        tasks = new TaskSupport(this, messageLabel, this::refreshAll, this::setBusy);

        buildMenu();
        buildLayout(repositoryPanel, branchPanel, diffPanel, operationPanel, analysisPanel, insightsPanel);
        wireActions();

        service.addListener(new RepositoryListener() {
            @Override
            public void repositoryChanged(Repository repository) {
                SwingUtilities.invokeLater(() -> {
                    repositoryLabel.setText(repository == null
                            ? "No repository open"
                            : repository.name() + " - " + repository.path());
                });
            }

            @Override
            public void statusMessage(String message) {
                SwingUtilities.invokeLater(() -> messageLabel.setText(message));
            }
        });
        refreshAll();
    }

    private void buildMenu() {
        JMenuItem openItem = new JMenuItem("Open repository");
        openItem.addActionListener(event -> openRepository());
        JMenuItem initItem = new JMenuItem("Initialize repository");
        initItem.addActionListener(event -> initializeRepository());
        JMenuItem exitItem = new JMenuItem("Exit");
        exitItem.addActionListener(event -> dispose());

        JMenu repositoryMenu = new JMenu("Repository");
        repositoryMenu.add(openItem);
        repositoryMenu.add(initItem);
        repositoryMenu.addSeparator();
        repositoryMenu.add(exitItem);

        JMenuBar menuBar = new JMenuBar();
        menuBar.add(repositoryMenu);
        setJMenuBar(menuBar);
    }

    private void buildLayout(
            RepositoryPanel repositoryPanel,
            BranchPanel branchPanel,
            DiffPanel diffPanel,
            OperationPanel operationPanel,
            AnalysisPanel analysisPanel,
            InsightsPanel insightsPanel) {

        UiTheme.primary(openButton);
        UiTheme.primary(initButton);
        UiTheme.secondary(refreshButton);

        UiTheme.GradientPanel header = new UiTheme.GradientPanel();
        JPanel titleArea = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        titleArea.setOpaque(false);
        JLabel brand = new JLabel("RepoScope");
        brand.setFont(new Font("Segoe UI", Font.BOLD, 22));
        brand.setForeground(Color.WHITE);
        JLabel tagline = new JLabel("   local Git intelligence");
        tagline.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        tagline.setForeground(new Color(206, 231, 245));
        titleArea.add(brand);
        titleArea.add(tagline);

        JToolBar toolBar = new JToolBar();
        toolBar.setFloatable(false);
        toolBar.setOpaque(false);
        toolBar.setBackground(new Color(0, 0, 0, 0));
        toolBar.add(openButton);
        toolBar.add(initButton);
        toolBar.addSeparator();
        toolBar.add(refreshButton);

        repositoryLabel.setForeground(Color.WHITE);
        repositoryLabel.setFont(new Font("Segoe UI", Font.BOLD, 12));
        header.add(titleArea, BorderLayout.NORTH);
        header.add(toolBar, BorderLayout.CENTER);
        header.add(repositoryLabel, BorderLayout.SOUTH);
        header.setBorder(BorderFactory.createEmptyBorder(10, 16, 10, 16));
        add(header, BorderLayout.NORTH);

        tabs = new JTabbedPane();
        tabs.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        tabs.addTab("Repository", repositoryPanel);
        tabs.addTab("Branches", branchPanel);
        tabs.addTab("Diff", diffPanel);
        tabs.addTab("Operations", operationPanel);
        tabs.addTab("Analysis", analysisPanel);
        tabs.addTab("Insights", insightsPanel);
        UiTheme.styleTabs(tabs);
        add(tabs, BorderLayout.CENTER);

        messageLabel.setFont(new Font("Segoe UI", Font.ITALIC, 12));
        messageLabel.setForeground(UiTheme.MUTED);
        JPanel bottom = new JPanel();
        bottom.setLayout(new BoxLayout(bottom, BoxLayout.Y_AXIS));
        bottom.setBackground(UiTheme.SURFACE);
        bottom.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, UiTheme.BORDER),
                BorderFactory.createEmptyBorder(6, 14, 6, 14)));
        bottom.add(messageLabel);
        add(bottom, BorderLayout.SOUTH);
    }

    private void wireActions() {
        openButton.addActionListener(event -> openRepository());
        initButton.addActionListener(event -> initializeRepository());
        refreshButton.addActionListener(event -> tasks.run("Refreshing...", () -> { }));
    }

    private void openRepository() {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        chooser.setDialogTitle("Open a local Git repository");
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        openRepository(chooser.getSelectedFile().toPath());
    }

    /** Opens a repository passed from outside the UI, for example as a command-line argument. */
    public void openRepository(Path path) {
        tasks.run("Opening repository...", () -> service.openRepository(path));
    }

    private void applyWorkspace(WorkspaceSnapshot snapshot) {
        openRepository(Path.of(snapshot.repositoryPath()));
        for (int i = 0; i < tabs.getTabCount(); i++) {
            if (tabs.getTitleAt(i).equals(snapshot.currentTab())) {
                tabs.setSelectedIndex(i);
                break;
            }
        }
    }

    private void initializeRepository() {
        String input = JOptionPane.showInputDialog(
                this,
                "Folder path for the new repository:",
                "Initialize repository",
                JOptionPane.QUESTION_MESSAGE);
        if (input == null || input.isBlank()) {
            return;
        }
        Path selected = Path.of(input.trim());
        tasks.run("Initializing repository...", () -> service.initializeRepository(selected));
    }

    private void refreshAll() {
        refreshers.forEach(Runnable::run);
        if (service.currentRepository().isEmpty()) {
            repositoryLabel.setText("No repository open");
        }
    }

    private void setBusy(boolean busy) {
        openButton.setEnabled(!busy);
        initButton.setEnabled(!busy);
        refreshButton.setEnabled(!busy);
    }
}
