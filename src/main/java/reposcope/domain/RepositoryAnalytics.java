package reposcope.domain;

import java.util.List;

/** Dashboard metrics derived from local Git history. */
public record RepositoryAnalytics(
        int totalCommits,
        int totalBranches,
        int activeBranches,
        int inactiveBranches,
        List<ContributorActivity> contributors,
        List<MonthlyActivity> monthlyActivity,
        List<FileRelation> frequentFiles) {

    public RepositoryAnalytics {
        contributors = List.copyOf(contributors);
        monthlyActivity = List.copyOf(monthlyActivity);
        frequentFiles = List.copyOf(frequentFiles);
    }
}
