package reposcope.domain;

import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;

/** Serializable snapshot of the current analysis-session inputs and outputs. */
public record AnalysisSessionSnapshot(
        int version,
        Instant savedAt,
        String baseBranch,
        String compareBranch,
        String selectedFile,
        String riskReport,
        String cleanupReport,
        String coChangeReport) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    public static final int CURRENT_VERSION = 1;
}
