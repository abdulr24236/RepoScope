package reposcope.git;

import org.junit.jupiter.api.Test;
import reposcope.domain.ChangeType;
import reposcope.domain.RepositoryStatus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GitStatusParserTest {

    private final GitStatusParser parser = new GitStatusParser();

    @Test
    void parsesBranchStagedModifiedUntrackedAndConflicts() {
        String output = """
                ## master...origin/master [ahead 1]
                M  src/App.java
                A  src/NewFile.java
                 D docs/old.md
                ?? scratch.txt
                UU conflict.txt
                """;

        RepositoryStatus status = parser.parse(output);

        assertEquals("master", status.currentBranch());
        assertTrue(status.staged().stream().anyMatch(change ->
                change.path().equals("src/App.java")
                        && change.type() == ChangeType.MODIFIED
                        && change.staged()));
        assertTrue(status.staged().stream().anyMatch(change ->
                change.path().equals("src/NewFile.java")
                        && change.type() == ChangeType.ADDED));
        assertTrue(status.unstaged().stream().anyMatch(change ->
                change.path().equals("docs/old.md")
                        && change.type() == ChangeType.DELETED));
        assertTrue(status.untracked().stream().anyMatch(change ->
                change.path().equals("scratch.txt")));
        assertTrue(status.conflicting().stream().anyMatch(change ->
                change.path().equals("conflict.txt")));
    }

    @Test
    void handlesUnbornBranchHeader() {
        RepositoryStatus status = parser.parse("## No commits yet on main\n");
        assertEquals("main", status.currentBranch());
        assertTrue(status.changes().isEmpty());
    }
}
