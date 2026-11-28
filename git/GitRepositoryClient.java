package reposcope.git;

import reposcope.domain.Branch;
import reposcope.domain.BranchComparison;
import reposcope.domain.Commit;
import reposcope.domain.CommitFiles;
import reposcope.domain.ConflictContent;
import reposcope.domain.FileChange;
import reposcope.domain.FileDiff;
import reposcope.domain.GitOperation;
import reposcope.domain.LineRange;
import reposcope.domain.OperationStatus;
import reposcope.domain.Repository;
import reposcope.domain.RepositoryStatus;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Adapter that implements RepoScope operations with the local Git CLI. */
public final class GitRepositoryClient {

    private static final String HISTORY_FORMAT =
            "--pretty=format:%H%x1f%h%x1f%an%x1f%aI%x1f%s%x1f%P%x1e";
    private static final String COMMIT_FILES_FORMAT =
            "--pretty=format:%x1e%H%x1f%aI%x1f%s";

    private final GitCommandRunner runner;
    private final GitStatusParser statusParser = new GitStatusParser();
    private final GitHistoryParser historyParser = new GitHistoryParser();
    private final GitBranchParser branchParser = new GitBranchParser();
    private final GitDiffParser diffParser = new GitDiffParser();
    private final GitCommitFilesParser commitFilesParser = new GitCommitFilesParser();

    public GitRepositoryClient() {
        this(new GitCommandRunner());
    }

    public GitRepositoryClient(GitCommandRunner runner) {
        this.runner = runner;
    }

    // ------------------------------------------------------------------
    // Repository lifecycle, status and history (Milestone 1)
    // ------------------------------------------------------------------

    public Repository open(Path path) {
        Path absolute = path.toAbsolutePath().normalize();
        if (!Files.isDirectory(absolute)) {
            throw new GitCommandException("Not a directory: " + absolute);
        }
        GitResult result = runner.executeChecked(absolute, "rev-parse", "--show-toplevel");
        Path root = Path.of(result.output().trim()).toAbsolutePath().normalize();
        String name = root.getFileName() == null ? root.toString() : root.getFileName().toString();
        return new Repository(name, root);
    }

    public Repository initialize(Path path) {
        Path absolute = path.toAbsolutePath().normalize();
        try {
            Files.createDirectories(absolute);
        } catch (IOException e) {
            throw new GitCommandException("Could not create directory: " + absolute, e);
        }
        runner.executeChecked(absolute, "init");
        return open(absolute);
    }

    /** True when {@code HEAD} resolves to a commit. */
    public boolean hasCommits(Repository repository) {
        return runner.execute(repository.path(), "rev-parse", "--verify", "--quiet", "HEAD").success();
    }

    public RepositoryStatus status(Repository repository) {
        GitResult result = runner.executeChecked(
                repository.path(), "status", "--porcelain=v1", "--branch");
        return statusParser.parse(result.output());
    }

    public void stage(Repository repository, List<String> paths) {
        if (paths.isEmpty()) {
            return;
        }
        List<String> arguments = new ArrayList<>(List.of("add", "--"));
        arguments.addAll(paths);
        runner.executeChecked(repository.path(), arguments);
    }

    public void unstage(Repository repository, List<String> paths) {
        if (paths.isEmpty()) {
            return;
        }
        List<String> arguments = new ArrayList<>(List.of("reset", "--"));
        arguments.addAll(paths);
        runner.executeChecked(repository.path(), arguments);
    }

    public void commit(Repository repository, String message) {
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("Commit message must not be blank");
        }
        runner.executeChecked(repository.path(), "commit", "-m", message);
    }

    public List<Commit> history(Repository repository, int limit) {
        if (!hasCommits(repository)) {
            return List.of();
        }
        int count = Math.max(1, limit);
        GitResult result = runner.executeChecked(
                repository.path(), "log", "--max-count=" + count, HISTORY_FORMAT);
        return historyParser.parse(result.output());
    }

    // ------------------------------------------------------------------
    // FR-04 — branch management
    // ------------------------------------------------------------------

    public List<Branch> branches(Repository repository) {
        if (!hasCommits(repository)) {
            return List.of();
        }
        GitResult listing = runner.executeChecked(repository.path(), "branch",
                "--format=%(refname:short)\t%(HEAD)\t%(objectname:short)");
        GitResult merged = runner.executeChecked(repository.path(), "branch", "--merged");
        return branchParser.parse(listing.output(), merged.output());
    }

    public void createBranch(Repository repository, String name) {
        requireName(name, "Branch name");
        runner.executeChecked(repository.path(), "branch", name);
    }

    public void switchBranch(Repository repository, String name) {
        requireName(name, "Branch name");
        runner.executeChecked(repository.path(), "switch", name);
    }

    public void renameBranch(Repository repository, String oldName, String newName) {
        requireName(oldName, "Current branch name");
        requireName(newName, "New branch name");
        runner.executeChecked(repository.path(), "branch", "-m", oldName, newName);
    }

    public void deleteBranch(Repository repository, String name) {
        requireName(name, "Branch name");
        runner.executeChecked(repository.path(), "branch", "-d", name);
    }

    public BranchComparison compareBranches(Repository repository, String base, String compare) {
        requireName(base, "Base branch");
        requireName(compare, "Compare branch");

        GitResult counts = runner.executeChecked(
                repository.path(), "rev-list", "--left-right", "--count", base + "..." + compare);
        String[] parts = counts.output().trim().split("\\s+");
        if (parts.length < 2) {
            throw new GitCommandException("Unexpected branch comparison result: " + counts.output());
        }
        int behind = Integer.parseInt(parts[0]);
        int ahead = Integer.parseInt(parts[1]);

        return new BranchComparison(
                base,
                compare,
                historyRange(repository, compare + ".." + base),
                historyRange(repository, base + ".." + compare),
                behind,
                ahead);
    }

    private List<Commit> historyRange(Repository repository, String range) {
        GitResult result = runner.executeChecked(repository.path(), "log", HISTORY_FORMAT, range);
        return historyParser.parse(result.output());
    }

    // ------------------------------------------------------------------
    // FR-05 — diffs
    // ------------------------------------------------------------------

    public List<FileDiff> workingTreeDiff(Repository repository, String path) {
        List<String> arguments = new ArrayList<>(List.of("diff", "--no-ext-diff", "--"));
        addPath(arguments, path);
        return diffParser.parse(runner.executeChecked(repository.path(), arguments).output());
    }

    public List<FileDiff> stagedDiff(Repository repository, String path) {
        List<String> arguments = new ArrayList<>(List.of("diff", "--cached", "--no-ext-diff", "--"));
        addPath(arguments, path);
        return diffParser.parse(runner.executeChecked(repository.path(), arguments).output());
    }

    public List<FileDiff> commitDiff(Repository repository, String commitId, String path) {
        requireName(commitId, "Commit ID");
        List<String> arguments = new ArrayList<>(List.of("show", "--format=", "--no-ext-diff", commitId, "--"));
        addPath(arguments, path);
        return diffParser.parse(runner.executeChecked(repository.path(), arguments).output());
    }

    public List<FileDiff> branchDiff(Repository repository, String fromRef, String toRef, String path) {
        requireName(fromRef, "From branch");
        requireName(toRef, "To branch");
        List<String> arguments = new ArrayList<>(List.of("diff", "--no-ext-diff", fromRef, toRef, "--"));
        addPath(arguments, path);
        return diffParser.parse(runner.executeChecked(repository.path(), arguments).output());
    }

    private void addPath(List<String> arguments, String path) {
        if (path != null && !path.isBlank()) {
            arguments.add(path.strip());
        }
    }

    // ------------------------------------------------------------------
    // FR-08 / FR-09 / FR-10 — read-only analysis support
    // ------------------------------------------------------------------

    /** Returns the best common ancestor of two refs. */
    public String mergeBase(Repository repository, String left, String right) {
        requireName(left, "Left ref");
        requireName(right, "Right ref");
        GitResult result = runner.executeChecked(repository.path(), "merge-base", left, right);
        String id = result.output().trim();
        if (id.isEmpty()) {
            throw new GitCommandException("No merge base found for " + left + " and " + right);
        }
        return id;
    }

    /** Files whose content differs between two refs. */
    public List<String> changedFiles(Repository repository, String fromRef, String toRef) {
        requireName(fromRef, "From ref");
        requireName(toRef, "To ref");
        GitResult result = runner.executeChecked(
                repository.path(), "diff", "--name-only", "--no-ext-diff", fromRef, toRef);
        return parsePaths(result.output());
    }

    /** Changed line intervals for one file between two refs, using {@code --unified=0}. */
    public List<LineRange> changedRanges(Repository repository, String fromRef, String toRef, String path) {
        requireName(fromRef, "From ref");
        requireName(toRef, "To ref");
        requireName(path, "File path");
        List<String> arguments = new ArrayList<>(List.of(
                "diff", "--unified=0", "--no-ext-diff", fromRef, toRef, "--"));
        arguments.add(path);
        return diffParser.changedRanges(runner.executeChecked(repository.path(), arguments).output());
    }

    /** Recent commits with the files each one touched. */
    public List<CommitFiles> commitFilesHistory(Repository repository, int limit) {
        if (!hasCommits(repository)) {
            return List.of();
        }
        int count = Math.max(1, limit);
        GitResult result = runner.executeChecked(
                repository.path(), "log", "--all", "--max-count=" + count,
                COMMIT_FILES_FORMAT, "--name-only", "--no-renames");
        return commitFilesParser.parse(result.output());
    }

    /** Most recent commit reachable from a ref. */
    public Commit latestCommit(Repository repository, String ref) {
        requireName(ref, "Ref");
        if (!hasCommits(repository)) {
            throw new GitCommandException("Repository has no commits yet");
        }
        GitResult result = runner.executeChecked(repository.path(), "log", "-1", HISTORY_FORMAT, ref);
        return historyParser.parse(result.output()).stream()
                .findFirst()
                .orElseThrow(() -> new GitCommandException("No commit found for " + ref));
    }

    /** Commits from all local branches in topological order, newest first. */
    public List<Commit> allCommits(Repository repository, int limit) {
        if (!hasCommits(repository)) {
            return List.of();
        }
        int count = Math.max(1, limit);
        GitResult result = runner.executeChecked(
                repository.path(), "log", "--branches", "--topo-order",
                "--max-count=" + count, HISTORY_FORMAT);
        return historyParser.parse(result.output());
    }

    /** Local branch name to full target commit ID. */
    public Map<String, String> branchTips(Repository repository) {
        if (!hasCommits(repository)) {
            return Map.of();
        }
        GitResult result = runner.executeChecked(
                repository.path(), "for-each-ref",
                "--format=%(refname:short)%09%(objectname)", "refs/heads");
        Map<String, String> tips = new LinkedHashMap<>();
        for (String line : result.output().split("\\R")) {
            if (line.isBlank()) {
                continue;
            }
            String[] fields = line.split("\\t", -1);
            if (fields.length == 2) {
                tips.put(fields[0].trim(), fields[1].trim());
            }
        }
        return tips;
    }

    private List<String> parsePaths(String output) {
        return output.lines()
                .map(String::strip)
                .filter(line -> !line.isEmpty())
                .map(line -> line.replace('\\', '/'))
                .toList();
    }

    // ------------------------------------------------------------------
    // FR-06 / FR-07 — rebase, cherry-pick and conflict management
    // ------------------------------------------------------------------

    public OperationStatus startRebase(Repository repository, String upstream) {
        requireName(upstream, "Upstream branch");
        GitResult result = runner.execute(repository.path(), "rebase", upstream);
        OperationStatus after = operationStatus(repository);
        if (after.inProgress()) {
            return after.withMessage("Rebase stopped: resolve conflicts, then continue or abort");
        }
        if (!result.success()) {
            throw failure(result, "Rebase failed");
        }
        return after.withMessage("Rebase completed");
    }

    public OperationStatus startCherryPick(Repository repository, String commitId) {
        requireName(commitId, "Commit ID");
        GitResult result = runner.execute(repository.path(), "cherry-pick", commitId);
        OperationStatus after = operationStatus(repository);
        if (after.inProgress()) {
            return after.withMessage("Cherry-pick stopped: resolve conflicts, then continue or abort");
        }
        if (!result.success()) {
            throw failure(result, "Cherry-pick failed");
        }
        return after.withMessage("Cherry-pick completed");
    }

    public OperationStatus continueOperation(Repository repository) {
        OperationStatus before = operationStatus(repository);
        if (!before.inProgress()) {
            throw new IllegalStateException("No rebase or cherry-pick is in progress");
        }
        String command = before.type() == GitOperation.REBASE ? "rebase" : "cherry-pick";
        GitResult result = runner.execute(repository.path(), command, "--continue");
        OperationStatus after = operationStatus(repository);
        if (after.inProgress()) {
            return after.withMessage("Operation still has unresolved conflicts");
        }
        if (!result.success()) {
            throw failure(result, "Could not continue " + before.type());
        }
        return after.withMessage(before.type() + " completed");
    }

    public OperationStatus abortOperation(Repository repository) {
        OperationStatus before = operationStatus(repository);
        if (!before.inProgress()) {
            throw new IllegalStateException("No rebase or cherry-pick is in progress");
        }
        String command = before.type() == GitOperation.REBASE ? "rebase" : "cherry-pick";
        GitResult result = runner.execute(repository.path(), command, "--abort");
        OperationStatus after = operationStatus(repository);
        if (!result.success()) {
            throw failure(result, "Could not abort " + before.type());
        }
        return after.withMessage(before.type() + " aborted");
    }

    public OperationStatus operationStatus(Repository repository) {
        Path gitDir = gitDirectory(repository);
        GitOperation type = GitOperation.NONE;
        if (Files.isDirectory(gitDir.resolve("rebase-merge"))
                || Files.isDirectory(gitDir.resolve("rebase-apply"))) {
            type = GitOperation.REBASE;
        } else if (Files.isRegularFile(gitDir.resolve("CHERRY_PICK_HEAD"))) {
            type = GitOperation.CHERRY_PICK;
        }

        if (type == GitOperation.NONE) {
            return OperationStatus.idle();
        }

        List<String> conflicts = status(repository).conflicting().stream()
                .map(FileChange::path)
                .toList();
        String message = type == GitOperation.REBASE
                ? "Rebase in progress - " + conflicts.size() + " conflict(s)"
                : "Cherry-pick in progress - " + conflicts.size() + " conflict(s)";
        return new OperationStatus(type, true, conflicts, message);
    }

    public ConflictContent conflictContent(Repository repository, String path) {
        String ours = showStage(repository, path, 2);
        String theirs = showStage(repository, path, 3);
        String workingCopy = readWorkingCopy(repository, path);
        return new ConflictContent(path, ours, theirs, workingCopy);
    }

    public void markResolved(Repository repository, String path, String content) {
        Path target = safePath(repository, path);
        try {
            Files.createDirectories(target.getParent());
            Files.writeString(target, content == null ? "" : content, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new GitCommandException("Could not write resolved file: " + path, e);
        }
        stage(repository, List.of(path));
    }

    private String showStage(Repository repository, String path, int stage) {
        GitResult result = runner.execute(repository.path(), "show", ":" + stage + ":" + path);
        return result.success() ? result.output() : "";
    }

    private String readWorkingCopy(Repository repository, String path) {
        Path target = safePath(repository, path);
        if (!Files.isRegularFile(target)) {
            return "";
        }
        try {
            return Files.readString(target, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new GitCommandException("Could not read file: " + path, e);
        }
    }

    private Path safePath(Repository repository, String path) {
        requireName(path, "File path");
        Path resolved = repository.path().resolve(path).normalize();
        if (!resolved.startsWith(repository.path().normalize())) {
            throw new GitCommandException("Path is outside the repository: " + path);
        }
        return resolved;
    }

    private Path gitDirectory(Repository repository) {
        GitResult result = runner.executeChecked(repository.path(), "rev-parse", "--git-dir");
        Path gitDir = Path.of(result.output().trim());
        return gitDir.isAbsolute() ? gitDir.normalize() : repository.path().resolve(gitDir).normalize();
    }

    private GitCommandException failure(GitResult result, String prefix) {
        String detail = result.output().isBlank() ? "no output" : result.output().trim();
        return new GitCommandException(prefix + " (exit " + result.exitCode() + ")\n" + detail);
    }

    private void requireName(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(label + " must not be blank");
        }
    }
}
