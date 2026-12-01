package reposcope.persistence;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import reposcope.domain.AnalysisSessionSnapshot;
import reposcope.domain.WorkspaceSnapshot;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SnapshotServiceTest {

    @TempDir
    Path directory;

    @Test
    void workspaceRoundTripPreservesState() {
        SnapshotService service = new SnapshotService();
        Path file = directory.resolve("workspace.ser");
        WorkspaceSnapshot snapshot = new WorkspaceSnapshot(
                WorkspaceSnapshot.CURRENT_VERSION,
                Instant.parse("2026-01-01T00:00:00Z"),
                "C:/repo",
                "Insights",
                Map.of("repositoryName", "demo"));

        service.saveWorkspace(file, snapshot);
        WorkspaceSnapshot restored = service.loadWorkspace(file);

        assertEquals(snapshot.repositoryPath(), restored.repositoryPath());
        assertEquals("Insights", restored.currentTab());
        assertEquals("demo", restored.uiState().get("repositoryName"));
    }

    @Test
    void analysisSessionRoundTripPreservesReports() {
        SnapshotService service = new SnapshotService();
        Path file = directory.resolve("session.ser");
        AnalysisSessionSnapshot snapshot = new AnalysisSessionSnapshot(
                AnalysisSessionSnapshot.CURRENT_VERSION,
                Instant.now(),
                "main",
                "feature",
                "src/App.java",
                "risk report",
                "cleanup report",
                "co-change report");

        service.saveAnalysisSession(file, snapshot);
        AnalysisSessionSnapshot restored = service.loadAnalysisSession(file);

        assertEquals("feature", restored.compareBranch());
        assertEquals("risk report", restored.riskReport());
    }

    @Test
    void corruptedAndIncompatibleSnapshotsAreRejectedClearly() throws IOException {
        SnapshotService service = new SnapshotService();
        Path corrupted = directory.resolve("corrupted.ser");
        Files.writeString(corrupted, "this is not serialized data");

        SnapshotException error = assertThrows(
                SnapshotException.class, () -> service.loadWorkspace(corrupted));
        assertTrue(error.getMessage().contains("workspace"));

        Path incompatible = directory.resolve("incompatible.ser");
        service.saveWorkspace(incompatible, new WorkspaceSnapshot(
                99, Instant.now(), "C:/repo", "Repository", Map.of()));

        SnapshotException versionError = assertThrows(
                SnapshotException.class, () -> service.loadWorkspace(incompatible));
        assertTrue(versionError.getMessage().contains("unsupported version"));
    }
}
