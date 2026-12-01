package reposcope.git;

import reposcope.domain.CommitFiles;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Parses {@code git log --pretty=format:... --name-only} output. */
public final class GitCommitFilesParser {

    private static final String FIELD = "\u001f";
    private static final String RECORD = "\u001e";

    public List<CommitFiles> parse(String output) {
        List<CommitFiles> commits = new ArrayList<>();

        for (String rawRecord : output.split(RECORD)) {
            String record = rawRecord.strip();
            if (record.isEmpty()) {
                continue;
            }
            String[] lines = record.split("\\R", -1);
            if (lines.length == 0) {
                continue;
            }
            String[] fields = lines[0].split(FIELD, -1);
            if (fields.length < 3) {
                continue;
            }

            List<String> files = new ArrayList<>();
            for (int i = 1; i < lines.length; i++) {
                String file = lines[i].strip();
                if (!file.isEmpty()) {
                    files.add(file.replace('\\', '/'));
                }
            }
            commits.add(new CommitFiles(
                    fields[0].strip(),
                    fields[2],
                    parseInstant(fields[1]),
                    files));
        }
        return List.copyOf(commits);
    }

    private Instant parseInstant(String value) {
        try {
            return Instant.parse(value.strip());
        } catch (RuntimeException e) {
            return Instant.EPOCH;
        }
    }
}
