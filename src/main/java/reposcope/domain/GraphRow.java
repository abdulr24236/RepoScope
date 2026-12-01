package reposcope.domain;

import java.util.List;

/** One commit positioned in the visual commit graph. */
public record GraphRow(
        Commit commit,
        int lane,
        List<Integer> parentLanes,
        List<String> branchNames,
        boolean merge) {

    public GraphRow {
        parentLanes = List.copyOf(parentLanes);
        branchNames = List.copyOf(branchNames);
    }
}
