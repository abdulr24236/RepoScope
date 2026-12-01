package reposcope.domain;

import java.time.Instant;
import java.util.List;

/** A commit and the files it touched, used for co-change analysis. */
public record CommitFiles(String id, String message, Instant committedAt, List<String> files) {

    public CommitFiles {
        files = List.copyOf(files);
    }
}
