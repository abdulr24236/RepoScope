package reposcope.git;

import org.junit.jupiter.api.Test;
import reposcope.domain.Commit;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GitHistoryParserTest {

    private final GitHistoryParser parser = new GitHistoryParser();

    @Test
    void parsesCommitFieldsAndParents() {
        String output = "aaa1111\u001fa1\u001fAlice\u001f2026-01-01T10:00:00Z\u001fFirst commit\u001f\u001e"
                + "bbb2222\u001fb2\u001fBob\u001f2026-01-02T11:30:00Z\u001fSecond commit\u001faaa1111\u001e";

        List<Commit> commits = parser.parse(output);

        assertEquals(2, commits.size());
        assertEquals("a1", commits.get(0).shortId());
        assertEquals(Instant.parse("2026-01-01T10:00:00Z"), commits.get(0).committedAt());
        assertTrue(commits.get(0).parentIds().isEmpty());
        assertEquals(List.of("aaa1111"), commits.get(1).parentIds());
    }

    @Test
    void ignoresBlankRecords() {
        assertTrue(parser.parse("\u001e\n\u001e").isEmpty());
    }
}
