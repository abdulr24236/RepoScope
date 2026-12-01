package reposcope.git;

import org.junit.jupiter.api.Test;
import reposcope.domain.DiffLine;
import reposcope.domain.FileDiff;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GitDiffParserTest {

    private final GitDiffParser parser = new GitDiffParser();

    @Test
    void parsesHunkLinesWithOldAndNewLineNumbers() {
        String diff = "diff --git a/src/App.java b/src/App.java\n"
                + "index 1234567..89abcde 100644\n"
                + "--- a/src/App.java\n"
                + "+++ b/src/App.java\n"
                + "@@ -1,3 +1,4 @@\n"
                + " context\n"
                + "-removed\n"
                + "+added\n"
                + "+extra\n";

        List<FileDiff> diffs = parser.parse(diff);

        assertEquals(1, diffs.size());
        FileDiff fileDiff = diffs.get(0);
        assertEquals("src/App.java", fileDiff.path());
        assertEquals(5, fileDiff.lines().size());
        assertEquals(DiffLine.Kind.HEADER, fileDiff.lines().get(0).kind());
        assertEquals(DiffLine.Kind.CONTEXT, fileDiff.lines().get(1).kind());
        assertEquals(1, fileDiff.lines().get(1).oldLine());
        assertEquals(DiffLine.Kind.REMOVED, fileDiff.lines().get(2).kind());
        assertEquals(2, fileDiff.lines().get(2).oldLine());
        assertEquals(DiffLine.Kind.ADDED, fileDiff.lines().get(3).kind());
        assertEquals(2, fileDiff.lines().get(3).newLine());
    }

    @Test
    void extractsChangedLineRangesFromZeroContextHunks() {
        String diff = "@@ -2 +2 @@\n"
                + "-old\n"
                + "+new\n"
                + "@@ -10,0 +11,2 @@\n"
                + "+one\n"
                + "+two\n"
                + "@@ -20,2 +0,0 @@\n"
                + "-x\n"
                + "-y\n";

        var ranges = parser.changedRanges(diff);

        assertEquals(3, ranges.size());
        assertEquals(2, ranges.get(0).start());
        assertEquals(2, ranges.get(0).end());
        assertEquals(11, ranges.get(1).start());
        assertEquals(12, ranges.get(1).end());
        assertEquals(20, ranges.get(2).start());
        assertEquals(21, ranges.get(2).end());
    }

    @Test
    void ignoresBinaryMetadata() {
        String diff = "diff --git a/image.png b/image.png\n"
                + "index abc..def 100644\n"
                + "Binary files a/image.png and b/image.png differ\n";

        List<FileDiff> diffs = parser.parse(diff);

        assertEquals(1, diffs.size());
        assertEquals("image.png", diffs.get(0).path());
        assertEquals(0, diffs.get(0).lines().size());
    }
}
