package reposcope.domain;

import java.util.List;

/** Unified diff for one file. */
public record FileDiff(String path, List<DiffLine> lines) {

    public FileDiff {
        lines = List.copyOf(lines);
    }
}
