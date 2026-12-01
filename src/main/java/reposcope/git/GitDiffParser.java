package reposcope.git;

import reposcope.domain.DiffLine;
import reposcope.domain.FileDiff;
import reposcope.domain.LineRange;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Parses unified diff output into display-ready file diffs. */
public final class GitDiffParser {

    private static final Pattern HUNK = Pattern.compile(
            "@@ -(\\d+)(?:,(\\d+))? \\+(\\d+)(?:,(\\d+))? @@.*");

    public List<FileDiff> parse(String output) {
        List<FileDiff> diffs = new ArrayList<>();
        MutableFileDiff current = null;
        int oldLine = 0;
        int newLine = 0;

        for (String line : output.split("\\R", -1)) {
            if (line.startsWith("diff --git ")) {
                if (current != null) {
                    diffs.add(current.toFileDiff());
                }
                current = new MutableFileDiff(pathFromHeader(line));
                oldLine = 0;
                newLine = 0;
                continue;
            }
            if (current == null || isMetadata(line)) {
                continue;
            }
            if (line.startsWith("@@")) {
                Matcher matcher = HUNK.matcher(line);
                if (matcher.matches()) {
                    oldLine = Integer.parseInt(matcher.group(1));
                    newLine = Integer.parseInt(matcher.group(3));
                }
                current.add(new DiffLine(DiffLine.Kind.HEADER, line, oldLine, newLine));
                continue;
            }
            if (line.startsWith("+")) {
                current.add(new DiffLine(DiffLine.Kind.ADDED, line.substring(1), -1, newLine++));
            } else if (line.startsWith("-")) {
                current.add(new DiffLine(DiffLine.Kind.REMOVED, line.substring(1), oldLine++, -1));
            } else if (line.startsWith(" ")) {
                current.add(new DiffLine(DiffLine.Kind.CONTEXT, line.substring(1), oldLine++, newLine++));
            }
            // Lines beginning with '\' are Git's "no newline at end of file" markers.
        }
        if (current != null) {
            diffs.add(current.toFileDiff());
        }
        return List.copyOf(diffs);
    }

    /**
     * Extracts the changed line intervals from {@code --unified=0} diff output.
     * The new-side range is preferred; for pure deletions the old-side range is used.
     */
    public List<LineRange> changedRanges(String output) {
        List<LineRange> ranges = new ArrayList<>();
        for (String line : output.split("\\R")) {
            if (!line.startsWith("@@")) {
                continue;
            }
            Matcher matcher = HUNK.matcher(line);
            if (!matcher.matches()) {
                continue;
            }
            int oldStart = Integer.parseInt(matcher.group(1));
            int oldCount = count(matcher.group(2));
            int newStart = Integer.parseInt(matcher.group(3));
            int newCount = count(matcher.group(4));

            int start = newCount == 0 ? oldStart : newStart;
            int length = newCount == 0 ? Math.max(1, oldCount) : newCount;
            ranges.add(new LineRange(start, start + length - 1));
        }
        return List.copyOf(ranges);
    }

    private int count(String value) {
        return value == null ? 1 : Integer.parseInt(value);
    }

    private String pathFromHeader(String header) {
        String value = header.substring("diff --git ".length()).strip();
        int b = value.indexOf(" b/");
        if (b >= 0) {
            return value.substring(b + 3);
        }
        int slash = value.indexOf('/');
        return slash >= 0 ? value.substring(slash + 1) : value;
    }

    private boolean isMetadata(String line) {
        return line.startsWith("index ")
                || line.startsWith("--- ")
                || line.startsWith("+++ ")
                || line.startsWith("new file mode")
                || line.startsWith("deleted file mode")
                || line.startsWith("old mode")
                || line.startsWith("new mode")
                || line.startsWith("similarity index")
                || line.startsWith("dissimilarity index")
                || line.startsWith("rename from")
                || line.startsWith("rename to")
                || line.startsWith("copy from")
                || line.startsWith("copy to")
                || line.startsWith("Binary files ");
    }

    private static final class MutableFileDiff {
        private final String path;
        private final List<DiffLine> lines = new ArrayList<>();

        private MutableFileDiff(String path) {
            this.path = Path.of(path).toString().replace('\\', '/');
        }

        private void add(DiffLine line) {
            lines.add(line);
        }

        private FileDiff toFileDiff() {
            return new FileDiff(path, lines);
        }
    }
}
