package reposcope.application;

import reposcope.analysis.BranchCleanupAdvisor;
import reposcope.analysis.CoChangeAnalyzer;
import reposcope.analysis.CommitGraphBuilder;
import reposcope.analysis.FileOverlapRiskAnalyzer;
import reposcope.analysis.RepositoryAnalyticsBuilder;
import reposcope.analysis.RiskAnalyzer;
import reposcope.domain.AnalysisSessionSnapshot;
import reposcope.domain.Branch;
import reposcope.domain.BranchComparison;
import reposcope.domain.CleanupCandidate;
import reposcope.domain.CoChangeResult;
import reposcope.domain.Commit;
import reposcope.domain.CommitFiles;
import reposcope.domain.CommitGraph;
import reposcope.domain.ConflictContent;
import reposcope.domain.FileDiff;
import reposcope.domain.GitOperation;
import reposcope.domain.OperationStatus;
import reposcope.domain.Repository;
import reposcope.domain.RepositoryAnalytics;
import reposcope.domain.RepositoryStatus;
import reposcope.domain.RiskReport;
import reposcope.domain.SavedReport;
import reposcope.domain.WorkspaceSnapshot;
import reposcope.git.GitRepositoryClient;
import reposcope.persistence.DatabaseService;
import reposcope.persistence.SnapshotService;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

/** Application service for RepoScope's local Git workflows. */
public final class RepositoryService {

    private final GitRepositoryClient git;
    private final RiskAnalyzer riskAnalyzer;
    private final BranchCleanupAdvisor cleanupAdvisor;
    private final CoChangeAnalyzer coChangeAnalyzer;
    private final CommitGraphBuilder graphBuilder = new CommitGraphBuilder();
    private final RepositoryAnalyticsBuilder analyticsBuilder;
    private final DatabaseService database = new DatabaseService();
    private final SnapshotService snapshots = new SnapshotService();
    private final List<RepositoryListener> listeners = new CopyOnWriteArrayList<>();
    private Repository currentRepository;
    private String lastAnalysisReport = "";
    private AnalysisSessionSnapshot currentAnalysisSession;

    public RepositoryService() {
        this(new GitRepositoryClient());
    }

    public RepositoryService(GitRepositoryClient git) {
        this.git = git;
        this.riskAnalyzer = new FileOverlapRiskAnalyzer(git);
        this.cleanupAdvisor = new BranchCleanupAdvisor(git);
        this.coChangeAnalyzer = new CoChangeAnalyzer(git);
        this.analyticsBuilder = new RepositoryAnalyticsBuilder(git);
    }

    // ------------------------------------------------------------------
    // FR-01 / FR-02 / FR-03
    // ------------------------------------------------------------------

    public void openRepository(Path path) {
        currentRepository = git.open(path);
        fireRepositoryChanged();
        fireStatusMessage("Opened " + currentRepository.path());
    }

    public void initializeRepository(Path path) {
        currentRepository = git.initialize(path);
        fireRepositoryChanged();
        fireStatusMessage("Initialized " + currentRepository.path());
    }

    public Optional<Repository> currentRepository() {
        return Optional.ofNullable(currentRepository);
    }

    public RepositoryStatus status() {
        return git.status(requireRepository());
    }

    public void stage(List<String> paths) {
        git.stage(requireRepository(), paths);
        fireRepositoryChanged();
        fireStatusMessage("Staged " + paths.size() + " file(s)");
    }

    public void unstage(List<String> paths) {
        git.unstage(requireRepository(), paths);
        fireRepositoryChanged();
        fireStatusMessage("Unstaged " + paths.size() + " file(s)");
    }

    public void commit(String message) {
        git.commit(requireRepository(), message);
        fireRepositoryChanged();
        fireStatusMessage("Commit created");
    }

    public List<Commit> history(int limit) {
        return git.history(requireRepository(), limit);
    }

    // ------------------------------------------------------------------
    // FR-04 — branches
    // ------------------------------------------------------------------

    public List<Branch> branches() {
        return git.branches(requireRepository());
    }

    public void createBranch(String name) {
        git.createBranch(requireRepository(), name);
        fireRepositoryChanged();
        fireStatusMessage("Created branch " + name);
    }

    public void switchBranch(String name) {
        git.switchBranch(requireRepository(), name);
        fireRepositoryChanged();
        fireStatusMessage("Switched to " + name);
    }

    public void renameBranch(String oldName, String newName) {
        git.renameBranch(requireRepository(), oldName, newName);
        fireRepositoryChanged();
        fireStatusMessage("Renamed " + oldName + " to " + newName);
    }

    public void deleteBranch(String name) {
        git.deleteBranch(requireRepository(), name);
        fireRepositoryChanged();
        fireStatusMessage("Deleted branch " + name);
    }

    public BranchComparison compareBranches(String base, String compare) {
        return git.compareBranches(requireRepository(), base, compare);
    }

    // ------------------------------------------------------------------
    // FR-05 — diffs
    // ------------------------------------------------------------------

    public List<FileDiff> workingTreeDiff(String path) {
        return git.workingTreeDiff(requireRepository(), path);
    }

    public List<FileDiff> stagedDiff(String path) {
        return git.stagedDiff(requireRepository(), path);
    }

    public List<FileDiff> commitDiff(String commitId, String path) {
        return git.commitDiff(requireRepository(), commitId, path);
    }

    public List<FileDiff> branchDiff(String fromRef, String toRef, String path) {
        return git.branchDiff(requireRepository(), fromRef, toRef, path);
    }

    // ------------------------------------------------------------------
    // FR-06 / FR-07 — rebase, cherry-pick and conflicts
    // ------------------------------------------------------------------

    public OperationStatus startRebase(String upstream) {
        OperationStatus status = git.startRebase(requireRepository(), upstream);
        fireRepositoryChanged();
        fireStatusMessage(status.message());
        return status;
    }

    public OperationStatus startCherryPick(String commitId) {
        OperationStatus status = git.startCherryPick(requireRepository(), commitId);
        fireRepositoryChanged();
        fireStatusMessage(status.message());
        return status;
    }

    public OperationStatus operationStatus() {
        return git.operationStatus(requireRepository());
    }

    public ConflictContent conflictContent(String path) {
        return git.conflictContent(requireRepository(), path);
    }

    public void markResolved(String path, String content) {
        git.markResolved(requireRepository(), path, content);
        fireRepositoryChanged();
        fireStatusMessage("Marked " + path + " as resolved");
    }

    public OperationStatus continueOperation() {
        OperationStatus status = git.continueOperation(requireRepository());
        fireRepositoryChanged();
        fireStatusMessage(status.message());
        return status;
    }

    public OperationStatus abortOperation() {
        OperationStatus status = git.abortOperation(requireRepository());
        fireRepositoryChanged();
        fireStatusMessage(status.message());
        return status;
    }

    public GitOperation currentOperation() {
        return operationStatus().type();
    }

    // ------------------------------------------------------------------
    // FR-08 / FR-09 / FR-10 — repository analysis
    // ------------------------------------------------------------------

    public RiskReport assessMergeRisk(String base, String compare) {
        return riskAnalyzer.analyze(requireRepository(), base, compare);
    }

    public List<CleanupCandidate> cleanupCandidates() {
        return cleanupAdvisor.advise(requireRepository());
    }

    public CoChangeResult coChanges(String file, int limit) {
        return coChangeAnalyzer.analyze(requireRepository(), file, limit);
    }

    public List<String> knownFiles() {
        return coChangeAnalyzer.knownFiles(requireRepository());
    }

    public List<CommitFiles> commitFilesHistory(int limit) {
        return git.commitFilesHistory(requireRepository(), limit);
    }

    // ------------------------------------------------------------------
    // FR-11 / FR-12 — graph and dashboard
    // ------------------------------------------------------------------

    public CommitGraph commitGraph(int limit) {
        Repository repository = requireRepository();
        return graphBuilder.build(git.allCommits(repository, limit), git.branchTips(repository));
    }

    public RepositoryAnalytics analytics(int inactiveDays) {
        return analyticsBuilder.build(requireRepository(), inactiveDays);
    }

    // ------------------------------------------------------------------
    // FR-13 / FR-14 / FR-15 — database synchronisation and reports
    // ------------------------------------------------------------------

    public void synchronizeDatabase() {
        Repository repository = requireRepository();
        database.synchronize(repository, git.allCommits(repository, 2000), branches());
        fireStatusMessage("Repository metadata and commit history synchronised");
    }

    public Long saveReport(String reportType, String title, String content) {
        Repository repository = requireRepository();
        Long id = database.saveReport(
                repository.path().toAbsolutePath().normalize().toString(),
                reportType, title, content);
        fireStatusMessage("Analysis report saved as #" + id);
        return id;
    }

    public List<SavedReport> savedReports() {
        return database.listReports();
    }

    public String reportContent(Long id) {
        return database.readReport(id);
    }

    // ------------------------------------------------------------------
    // FR-16 / FR-17 — serialized snapshots
    // ------------------------------------------------------------------

    public void saveWorkspace(Path path, WorkspaceSnapshot snapshot) {
        snapshots.saveWorkspace(path, snapshot);
        fireStatusMessage("Workspace snapshot saved");
    }

    public WorkspaceSnapshot loadWorkspace(Path path) {
        return snapshots.loadWorkspace(path);
    }

    public void saveAnalysisSession(Path path, AnalysisSessionSnapshot snapshot) {
        snapshots.saveAnalysisSession(path, snapshot);
        fireStatusMessage("Analysis-session snapshot saved");
    }

    public AnalysisSessionSnapshot loadAnalysisSession(Path path) {
        return snapshots.loadAnalysisSession(path);
    }

    public void restoreAnalysisSession(AnalysisSessionSnapshot snapshot) {
        currentAnalysisSession = snapshot;
        fireRepositoryChanged();
        fireStatusMessage("Analysis session restored");
    }

    public AnalysisSessionSnapshot analysisSession() {
        return currentAnalysisSession;
    }

    public void captureAnalysisSession(AnalysisSessionSnapshot snapshot) {
        this.currentAnalysisSession = snapshot;
    }

    public String lastAnalysisReport() {
        return lastAnalysisReport;
    }

    public void setLastAnalysisReport(String report) {
        this.lastAnalysisReport = report == null ? "" : report;
    }

    // ------------------------------------------------------------------
    // Observer plumbing
    // ------------------------------------------------------------------

    public void addListener(RepositoryListener listener) {
        listeners.add(listener);
    }

    public void removeListener(RepositoryListener listener) {
        listeners.remove(listener);
    }

    private Repository requireRepository() {
        if (currentRepository == null) {
            throw new IllegalStateException("No repository is open");
        }
        return currentRepository;
    }

    private void fireRepositoryChanged() {
        listeners.forEach(listener -> listener.repositoryChanged(currentRepository));
    }

    private void fireStatusMessage(String message) {
        listeners.forEach(listener -> listener.statusMessage(message));
    }
}
