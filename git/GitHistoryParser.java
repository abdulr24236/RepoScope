package reposcope.git;

import reposcope.domain.Commit;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Parses history records produced with unit/record separators so commit messages
 * cannot break the format.
 */
public final class GitHistoryParser {

    private static final String FIELD = "\u001f";
    private static final String RECORD = "\u001e";

    public List<Commit> parse(String output) {
        List<Commit> commits = new ArrayList<>();
        for (String rawRecord : output.split(RECORD)) {
            String record = rawRecord.strip();
            if (record.isEmpty()) {
                continue;
            }
            String[] fields = record.split(FIELD, -1);
            if (fields.length < 5) {
                continue;
            }
            String id = fields[0];
            String shortId = fields[1];
            String author = fields[2];
            Instant committedAt = parseInstant(fields[3]);
            String message = fields[4];
            List<String> parents = fields.length > 5 && !fields[5].isBlank()
                    ? Arrays.asList(fields[5].split(" "))
                    : List.of();
            commits.add(new Commit(id, shortId, author, committedAt, message, parents));
        }
        return List.copyOf(commits);
    }

    private Instant parseInstant(String value) {
        try {
            return Instant.parse(value.trim());
        } catch (RuntimeException e) {
            return Instant.EPOCH;
        }
    }
}
