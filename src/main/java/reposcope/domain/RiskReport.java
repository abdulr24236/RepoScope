package reposcope.domain;

import java.util.List;

/** Read-only pre-merge risk report for two branches. */
public record RiskReport(
        String base,
        String compare,
        String commonAncestor,
        List<String> changedInBase,
        List<String> changedInCompare,
        List<String> overlappingFiles,
        List<String> potentialConflicts,
        RiskLevel riskLevel,
        List<String> reviewFiles,
        String rationale) {

    public RiskReport {
        changedInBase = List.copyOf(changedInBase);
        changedInCompare = List.copyOf(changedInCompare);
        overlappingFiles = List.copyOf(overlappingFiles);
        potentialConflicts = List.copyOf(potentialConflicts);
        reviewFiles = List.copyOf(reviewFiles);
    }
}
