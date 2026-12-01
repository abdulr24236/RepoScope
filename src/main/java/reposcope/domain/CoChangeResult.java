package reposcope.domain;

import java.time.Instant;
import java.util.List;

/** Files changed together with a selected file, with occurrence counts. */
public record CoChangeResult(
        String selectedFile,
        int commitsAnalyzed,
        List<FileRelation> relatedFiles) {

    public CoChangeResult {
        relatedFiles = List.copyOf(relatedFiles);
    }
}
