package reposcope.git;

import org.junit.jupiter.api.Test;
import reposcope.domain.Branch;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GitBranchParserTest {

    private final GitBranchParser parser = new GitBranchParser();

    @Test
    void readsCurrentBranchCommitAndMergedFlag() {
        String listing = "main\t*\taaa1111\nfeature/login\t\tbbb2222\n";
        String merged = "* main\n";

        List<Branch> branches = parser.parse(listing, merged);

        assertEquals(2, branches.size());
        assertTrue(branches.get(0).current());
        assertEquals("aaa1111", branches.get(0).commitId());
        assertTrue(branches.get(0).merged());
        assertFalse(branches.get(1).current());
        assertFalse(branches.get(1).merged());
    }
}
