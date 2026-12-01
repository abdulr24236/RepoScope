package reposcope.domain;

import java.time.Instant;
import java.util.List;

/** Commit metadata shown in history and the visual commit graph. */
public record Commit(
        String id,
        String shortId,
        String author,
        Instant committedAt,
        String message,
        List<String> parentIds) {

    public Commit {
        parentIds = List.copyOf(parentIds);
    }
}
