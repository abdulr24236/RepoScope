package reposcope.domain;

import java.util.List;

/** Result of comparing two local branches from the perspective of {@code base}. */
public record BranchComparison(
        String base,
        String compare,
        List<Commit> onlyInBase,
        List<Commit> onlyInCompare,
        int behind,
        int ahead) {

    public BranchComparison {
        onlyInBase = List.copyOf(onlyInBase);
        onlyInCompare = List.copyOf(onlyInCompare);
    }
}
