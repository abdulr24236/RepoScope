package reposcope.git;

import org.junit.jupiter.api.Test;
import reposcope.domain.CommitFiles;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GitCommitFilesParserTest {

    private final GitCommitFilesParser parser = new GitCommitFilesParser();

    @Test
    void parsesCommitFieldsAndChangedFiles() {
        String output = "\u001eaaa111\u001f2026-01-01T10:00:00Z\u001fFirst commit\n"
                + "a.txt\n"
                + "b.txt\n"
                + "\n"
                + "\u001ebbb222\u001f2026-01-02T11:30:00Z\u001fSecond commit\n"
                + "src\\App.java\n";

        List<CommitFiles> commits = parser.parse(output);

        assertEquals(2, commits.size());
        assertEquals("aaa111", commits.get(0).id());
        assertEquals("First commit", commits.get(0).message());
        assertEquals(List.of("a.txt", "b.txt"), commits.get(0).files());
        assertEquals(List.of("src/App.java"), commits.get(1).files());
    }
}
