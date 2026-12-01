package reposcope.domain;

import java.time.Instant;

/** Metadata for an analysis report stored in the database. */
public record SavedReport(Long id, String title, String reportType, String repositoryPath, Instant createdAt) {
}
