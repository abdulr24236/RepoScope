package reposcope.application;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import reposcope.domain.ChangeType;
import reposcope.domain.Commit;
import reposcope.domain.Repository;
import reposcope.domain.RepositoryAnalytics;
import reposcope.domain.RepositoryStatus;
import reposcope.git.GitCommandRunner;
import reposcope.git.GitRepositoryClient;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RepositoryServiceIntegrationTest {

    @TempDir
    Path directory;

    @Test
    void opensStagesCommitsAndReadsHistory() throws IOException {
        GitCommandRunner runner = new GitCommandRunner();
        runner.executeChecked(directory, "init");
        runner.executeChecked(directory, "config", "user.name", "RepoScope Test");
        runner.executeChecked(directory, "config", "user.email", "test@example.com");

        Path file = directory.resolve("README.txt");
        Files.writeString(file, "hello\n");

        RepositoryService service = new RepositoryService(new GitRepositoryClient(runner));
        service.openRepository(directory);
        Repository repository = service.currentRepository().orElseThrow();
        assertTrue(repository.path().isAbsolute());

        service.stage(List.of("README.txt"));
        RepositoryStatus stagedStatus = service.status();
        assertTrue(stagedStatus.staged().stream().anyMatch(change ->
                change.path().equals("README.txt")
                        && change.type() == ChangeType.ADDED));

        service.commit("first commit");
        List<Commit> commits = service.history(10);
        assertEquals(1, commits.size());
        assertEquals("first commit", commits.get(0).message());
        assertTrue(service.status().changes().isEmpty());

        Files.writeString(file, "changed\n");
        assertTrue(service.status().unstaged().stream().anyMatch(change ->
                change.path().equals("README.txt")));
    }

    @Test
    void freshlyInitializedRepositoryHasEmptyHistoryAndAnalytics() throws IOException {
        GitCommandRunner runner = new GitCommandRunner();
        runner.executeChecked(directory, "init");

        RepositoryService service = new RepositoryService(new GitRepositoryClient(runner));
        service.openRepository(directory);

        assertTrue(service.history(50).isEmpty());
        assertTrue(service.branches().isEmpty());
        assertTrue(service.commitGraph(50).rows().isEmpty());
        assertTrue(service.knownFiles().isEmpty());

        RepositoryAnalytics analytics = service.analytics(30);
        assertEquals(0, analytics.totalCommits());
        assertEquals(0, analytics.totalBranches());
        assertTrue(analytics.contributors().isEmpty());
        assertTrue(analytics.frequentFiles().isEmpty());

        service.synchronizeDatabase();
    }
}
