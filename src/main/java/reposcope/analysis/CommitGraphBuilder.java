package reposcope.analysis;

import reposcope.domain.Commit;
import reposcope.domain.CommitGraph;
import reposcope.domain.GraphRow;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Lays out commits into simple lanes for the visual graph. */
public final class CommitGraphBuilder {

    public CommitGraph build(List<Commit> commits, Map<String, String> branchTips) {
        Map<String, Integer> laneByCommit = assignLanes(commits);
        List<GraphRow> rows = new ArrayList<>();

        for (Commit commit : commits) {
            List<Integer> parentLanes = commit.parentIds().stream()
                    .map(laneByCommit::get)
                    .filter(lane -> lane != null)
                    .toList();
            List<String> labels = branchTips.entrySet().stream()
                    .filter(entry -> entry.getValue().equals(commit.id()))
                    .map(Map.Entry::getKey)
                    .sorted()
                    .toList();

            rows.add(new GraphRow(
                    commit,
                    laneByCommit.get(commit.id()),
                    parentLanes,
                    labels,
                    commit.parentIds().size() > 1));
        }
        return new CommitGraph(rows);
    }

    private Map<String, Integer> assignLanes(List<Commit> commits) {
        Map<String, Integer> lanes = new HashMap<>();
        Map<String, Integer> claimedLanes = new HashMap<>();
        int nextLane = 0;

        for (Commit current : commits) {
            int lane = claimedLanes.getOrDefault(current.id(), nextLane++);
            lanes.put(current.id(), lane);

            List<String> parents = current.parentIds();
            for (int i = 0; i < parents.size(); i++) {
                String parent = parents.get(i);
                if (!claimedLanes.containsKey(parent)) {
                    claimedLanes.put(parent, i == 0 ? lane : nextLane++);
                }
            }
        }
        return lanes;
    }
}
