package reposcope.application;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import reposcope.domain.Branch;
import reposcope.domain.BranchComparison;
import reposcope.domain.Commit;
import reposcope.domain.ConflictContent;
import reposcope.domain.GitOperation;
import reposcope.domain.OperationStatus;
import reposcope.git.GitCommandRunner;
import reposcope.git.GitRepositoryClient;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RepositoryWorkflowIntegrationTest {

    private static final String FILE = "file.txt";

    @TempDir
    Path directory;

    @Test
    void branchesCanBeCreatedRenamedAndDeleted() {
        RepositoryService service = seededService();
        String base = currentBranch(service);

        service.createBranch("temp");
        assertEquals(2, service.branches().size());
        assertTrue(service.branches().stream().anyMatch(branch -> branch.name().equals("temp")));

        service.renameBranch("temp", "renamed");
        assertTrue(service.branches().stream().anyMatch(branch -> branch.name().equals("renamed")));
        assertFalse(service.branches().stream().anyMatch(branch -> branch.name().equals("temp")));

        service.switchBranch(base);
        service.deleteBranch("renamed");
        assertEquals(1, service.branches().size());
    }

    @Test
    void comparesBranchesAndShowsDiffs() {
        RepositoryService service = seededService();
        String base = currentBranch(service);

        service.createBranch("feature");
        service.switchBranch("feature");
        commitChange(service, "feature\n", "feature change");
        String featureCommit = service.history(10).getFirst().id();

        service.switchBranch(base);
        commitChange(service, "main\n", "main change");

        BranchComparison comparison = service.compareBranches(base, "feature");
        assertEquals(1, comparison.behind());
        assertEquals(1, comparison.ahead());
        assertEquals(List.of("feature change"), comparison.onlyInCompare().stream().map(Commit::message).toList());

        assertFalse(service.branchDiff(base, "feature", FILE).isEmpty());
        assertFalse(service.commitDiff(featureCommit, FILE).isEmpty());

        writeFile("working\n");
        assertFalse(service.workingTreeDiff(FILE).isEmpty());
        service.stage(List.of(FILE));
        assertFalse(service.stagedDiff(FILE).isEmpty());
    }

    @Test
    void cherryPickConflictCanBeResolved() throws IOException {
        RepositoryService service = seededService();
        String base = currentBranch(service);

        service.createBranch("feature");
        service.switchBranch("feature");
        commitChange(service, "feature\n", "feature change");
        String featureCommit = service.history(10).getFirst().id();

        service.switchBranch(base);
        commitChange(service, "main\n", "main change");

        OperationStatus started = service.startCherryPick(featureCommit);
        assertEquals(GitOperation.CHERRY_PICK, started.type());
        assertTrue(started.inProgress());
        assertTrue(started.conflictingFiles().contains(FILE));

        ConflictContent content = service.conflictContent(FILE);
        assertFalse(content.ours().isBlank());
        assertFalse(content.theirs().isBlank());

        service.markResolved(FILE, "resolved\n");
        OperationStatus finished = service.continueOperation();
        assertFalse(finished.inProgress());
        assertEquals(GitOperation.NONE, finished.type());
        assertTrue(service.status().changes().isEmpty());
        assertEquals("resolved\n", readFile());
    }

    @Test
    void rebaseConflictCanBeResolved() throws IOException {
        RepositoryService service = seededService();
        String base = currentBranch(service);

        service.createBranch("topic");
        service.switchBranch("topic");
        commitChange(service, "topic\n", "topic change");

        service.switchBranch(base);
        commitChange(service, "main\n", "main change");

        service.switchBranch("topic");
        OperationStatus started = service.startRebase(base);
        assertEquals(GitOperation.REBASE, started.type());
        assertTrue(started.inProgress());
        assertTrue(started.conflictingFiles().contains(FILE));

        service.markResolved(FILE, "rebased\n");
        OperationStatus finished = service.continueOperation();
        assertFalse(finished.inProgress());
        assertEquals("rebased\n", readFile());
        assertTrue(service.status().changes().isEmpty());
    }

    @Test
    void operationsCanBeAborted() {
        RepositoryService service = seededService();
        String base = currentBranch(service);

        service.createBranch("conflict");
        service.switchBranch("conflict");
        commitChange(service, "conflict\n", "conflict change");
        String conflictCommit = service.history(10).getFirst().id();

        service.switchBranch(base);
        commitChange(service, "main\n", "main change");

        assertTrue(service.startCherryPick(conflictCommit).inProgress());
        OperationStatus aborted = service.abortOperation();
        assertFalse(aborted.inProgress());
        assertEquals("main\n", readFile());
    }

    private RepositoryService seededService() {
        GitCommandRunner runner = new GitCommandRunner();
        runner.executeChecked(directory, "init");
        runner.executeChecked(directory, "config", "user.name", "RepoScope Test");
        runner.executeChecked(directory, "config", "user.email", "test@example.com");

        writeFile("base\n");
        RepositoryService service = new RepositoryService(new GitRepositoryClient(runner));
        service.openRepository(directory);
        service.stage(List.of(FILE));
        service.commit("base");
        return service;
    }

    private void commitChange(RepositoryService service, String content, String message) {
        writeFile(content);
        service.stage(List.of(FILE));
        service.commit(message);
    }

    private void writeFile(String content) {
        try {
            Files.writeString(directory.resolve(FILE), content);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private String readFile() {
        try {
            return Files.readString(directory.resolve(FILE)).replace("\r\n", "\n");
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private String currentBranch(RepositoryService service) {
        return service.branches().stream()
                .filter(Branch::current)
                .findFirst()
                .orElseThrow()
                .name();
    }
}
