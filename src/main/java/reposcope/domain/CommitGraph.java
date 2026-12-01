package reposcope.domain;

import java.util.List;

/** Rows of the visual commit graph. */
public record CommitGraph(List<GraphRow> rows) {

    public CommitGraph {
        rows = List.copyOf(rows);
    }
}
