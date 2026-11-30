package reposcope.application;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import reposcope.domain.Branch;
import reposcope.domain.CleanupCandidate;
import reposcope.domain.CoChangeResult;
import reposcope.domain.RiskLevel;
import reposcope.domain.RiskReport;
import reposcope.git.GitCommandRunner;
import reposcope.git.GitRepositoryClient;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RepositoryAnalysisIntegrationTest {

    @TempDir
    Path directory;

    @Test
    void assessesRiskAndBuildsCleanupAndCoChangeAdvice() {
        RepositoryService service = seededService();
        String base = currentBranch(service);
        String initialCommit = service.history(10).getLast().id();

        service.createBranch("feature/risk");
        service.switchBranch("feature/risk");
        write("a.txt", "one\nFEATURE\nthree\n");
        write("feature.txt", "feature only\n");
        service.stage(List.of("a.txt", "feature.txt"));
        service.commit("Feature changes");

        service.switchBranch(base);
        write("a.txt", "one\nBASE\nthree\n");
        write("b.txt", "first\nsecond\n");
        service.stage(List.of("a.txt", "b.txt"));
        service.commit("Base changes");

        service.createBranch("old/cleanup");

        RiskReport report = service.assessMergeRisk(base, "feature/risk");
        assertEquals(RiskLevel.HIGH, report.riskLevel());
        assertEquals(initialCommit, report.commonAncestor());
        assertTrue(report.overlappingFiles().contains("a.txt"));
        assertTrue(report.potentialConflicts().contains("a.txt"));
        assertTrue(report.reviewFiles().contains("a.txt"));

        List<CleanupCandidate> candidates = service.cleanupCandidates();
        CleanupCandidate oldBranch = candidates.stream()
                .filter(candidate -> candidate.branch().equals("old/cleanup"))
                .findFirst()
                .orElseThrow();
        assertTrue(oldBranch.recommendDelete());
        assertEquals(0, oldBranch.uniqueCommits());

        CleanupCandidate featureBranch = candidates.stream()
                .filter(candidate -> candidate.branch().equals("feature/risk"))
                .findFirst()
                .orElseThrow();
        assertFalse(featureBranch.recommendDelete());
        assertEquals(1, featureBranch.uniqueCommits());

        assertTrue(service.knownFiles().containsAll(List.of("a.txt", "b.txt", "feature.txt")));
        CoChangeResult coChanges = service.coChanges("a.txt", 10);
        assertTrue(coChanges.commitsAnalyzed() >= 2);
        assertTrue(coChanges.relatedFiles().stream()
                .anyMatch(relation -> relation.file().equals("b.txt") && relation.coChangeCount() >= 1));
    }

    private RepositoryService seededService() {
        GitCommandRunner runner = new GitCommandRunner();
        runner.executeChecked(directory, "init");
        runner.executeChecked(directory, "config", "user.name", "Analysis Test");
        runner.executeChecked(directory, "config", "user.email", "analysis@example.com");

        write("a.txt", "one\ntwo\nthree\n");
        write("b.txt", "first\n");

        RepositoryService service = new RepositoryService(new GitRepositoryClient(runner));
        service.openRepository(directory);
        service.stage(List.of("a.txt", "b.txt"));
        service.commit("base");
        return service;
    }

    private String currentBranch(RepositoryService service) {
        return service.branches().stream()
                .filter(Branch::current)
                .findFirst()
                .orElseThrow()
                .name();
    }

    private void write(String name, String content) {
        try {
            Files.writeString(directory.resolve(name), content);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
