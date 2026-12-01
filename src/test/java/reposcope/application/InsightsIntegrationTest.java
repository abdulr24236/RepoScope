package reposcope.application;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import reposcope.domain.CommitGraph;
import reposcope.domain.RepositoryAnalytics;
import reposcope.git.GitCommandRunner;
import reposcope.git.GitRepositoryClient;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InsightsIntegrationTest {

    private static final String FILE = "file.txt";

    @TempDir
    Path directory;

    @Test
    void graphAndAnalyticsDescribeLocalHistory() {
        RepositoryService service = seededService();

        service.createBranch("feature");
        service.switchBranch("feature");
        commitChange(service, "feature\n", "feature change");

        CommitGraph graph = service.commitGraph(50);
        assertEquals(2, graph.rows().size());
        assertTrue(graph.rows().stream().anyMatch(row -> row.branchNames().contains("feature")));
        assertTrue(graph.rows().stream().anyMatch(row -> row.commit().message().equals("feature change")));

        RepositoryAnalytics analytics = service.analytics(30);
        assertEquals(2, analytics.totalCommits());
        assertEquals(2, analytics.totalBranches());
        assertEquals(2, analytics.activeBranches());
        assertEquals(0, analytics.inactiveBranches());
        assertEquals(1, analytics.contributors().size());
        assertEquals(1, analytics.monthlyActivity().size());
        assertFalse(analytics.frequentFiles().isEmpty());
        assertEquals(FILE, analytics.frequentFiles().getFirst().file());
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
}
