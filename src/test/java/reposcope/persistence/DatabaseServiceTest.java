package reposcope.persistence;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import reposcope.domain.Branch;
import reposcope.domain.Commit;
import reposcope.domain.Repository;
import reposcope.domain.SavedReport;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DatabaseServiceTest {

    @TempDir
    Path directory;

    @Test
    void synchronizesRepositoryAndSavesReports() {
        DatabaseService service = new DatabaseService();
        Repository repository = new Repository(
                "test-" + System.nanoTime(),
                directory.resolve("repo").toAbsolutePath().normalize());
        Commit commit = new Commit(
                "abc123", "abc123", "Tester", Instant.now(), "initial", List.of());
        Branch branch = new Branch("main", true, commit.id(), false);

        service.synchronize(repository, List.of(commit), List.of(branch));
        service.synchronize(repository, List.of(commit), List.of(branch));

        Long id = service.saveReport("", "Custom", "Report title", "Report body");
        List<SavedReport> reports = service.listReports();

        assertTrue(reports.stream().anyMatch(report -> report.id().equals(id)));
        assertEquals("Report body", service.readReport(id));
        assertEquals("Report title", reports.stream()
                .filter(report -> report.id().equals(id))
                .findFirst().orElseThrow().title());
    }
}
