package reposcope.analysis;

import org.junit.jupiter.api.Test;
import reposcope.domain.Commit;
import reposcope.domain.GraphRow;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommitGraphBuilderTest {

    @Test
    void mergeCommitGetsDistinctParentLanes() {
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        Commit merge = commit("m", List.of("a", "b"), now);
        Commit firstParent = commit("a", List.of("root"), now);
        Commit secondParent = commit("b", List.of("root"), now);
        Commit root = commit("root", List.of(), now);

        List<GraphRow> rows = new CommitGraphBuilder()
                .build(List.of(merge, firstParent, secondParent, root),
                        Map.of("main", "m", "feature", "b"))
                .rows();

        assertEquals(4, rows.size());
        GraphRow mergeRow = rows.getFirst();
        assertTrue(mergeRow.merge());
        assertEquals(0, mergeRow.lane());
        assertEquals(2, mergeRow.parentLanes().size());
        assertTrue(mergeRow.parentLanes().contains(0));
        assertTrue(mergeRow.parentLanes().contains(1));
        assertEquals(List.of("main"), mergeRow.branchNames());
        assertEquals(List.of("feature"), rows.get(2).branchNames());
    }

    private Commit commit(String id, List<String> parents, Instant time) {
        return new Commit(id, id.substring(0, 1), "Tester", time, id, parents);
    }
}
