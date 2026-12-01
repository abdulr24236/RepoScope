package reposcope.analysis;

import reposcope.domain.LineRange;
import reposcope.domain.Repository;
import reposcope.domain.RiskLevel;
import reposcope.domain.RiskReport;
import reposcope.git.GitRepositoryClient;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Strategy that estimates merge risk from files and line ranges changed on both
 * sides of a branch divergence. It is read-only and never performs a merge.
 */
public final class FileOverlapRiskAnalyzer implements RiskAnalyzer {

    private static final int LARGE_CHANGE_THRESHOLD = 10;

    private final GitRepositoryClient git;

    public FileOverlapRiskAnalyzer(GitRepositoryClient git) {
        this.git = git;
    }

    @Override
    public RiskReport analyze(Repository repository, String base, String compare) {
        String ancestor = git.mergeBase(repository, base, compare);
        List<String> baseFiles = git.changedFiles(repository, ancestor, base);
        List<String> compareFiles = git.changedFiles(repository, ancestor, compare);

        Set<String> overlap = new LinkedHashSet<>(baseFiles);
        overlap.retainAll(compareFiles);

        List<String> potentialConflicts = new ArrayList<>();
        for (String file : overlap) {
            List<LineRange> baseRanges = git.changedRanges(repository, ancestor, base, file);
            List<LineRange> compareRanges = git.changedRanges(repository, ancestor, compare, file);
            boolean lineOverlap = baseRanges.stream()
                    .anyMatch(left -> compareRanges.stream().anyMatch(left::overlaps));
            if (lineOverlap || baseRanges.isEmpty() || compareRanges.isEmpty()) {
                potentialConflicts.add(file);
            }
        }

        RiskLevel level;
        if (!potentialConflicts.isEmpty()) {
            level = RiskLevel.HIGH;
        } else if (!overlap.isEmpty() || baseFiles.size() + compareFiles.size() >= LARGE_CHANGE_THRESHOLD) {
            level = RiskLevel.MEDIUM;
        } else {
            level = RiskLevel.LOW;
        }

        List<String> reviewFiles = potentialConflicts.isEmpty()
                ? new ArrayList<>(overlap)
                : potentialConflicts;

        String rationale = switch (level) {
            case HIGH -> potentialConflicts.size()
                    + " file(s) have overlapping changes and are likely to conflict.";
            case MEDIUM -> overlap.isEmpty()
                    ? "No shared files, but the combined change set is large."
                    : overlap.size() + " file(s) changed on both branches; inspect them before merging.";
            case LOW -> "The branches touch different files with a small change set.";
        };

        return new RiskReport(
                base,
                compare,
                ancestor,
                baseFiles,
                compareFiles,
                new ArrayList<>(overlap),
                potentialConflicts,
                level,
                reviewFiles,
                rationale);
    }
}
