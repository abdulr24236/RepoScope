package reposcope.analysis;

import reposcope.domain.Branch;
import reposcope.domain.Commit;
import reposcope.domain.CommitFiles;
import reposcope.domain.ContributorActivity;
import reposcope.domain.FileRelation;
import reposcope.domain.MonthlyActivity;
import reposcope.domain.Repository;
import reposcope.domain.RepositoryAnalytics;
import reposcope.git.GitRepositoryClient;

import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Builds the dashboard metrics from read-only Git queries. */
public final class RepositoryAnalyticsBuilder {

    private static final int MAX_FILES = 10;

    private final GitRepositoryClient git;

    public RepositoryAnalyticsBuilder(GitRepositoryClient git) {
        this.git = git;
    }

    public RepositoryAnalytics build(Repository repository, int inactiveDays) {
        int historyLimit = 2000;
        List<Commit> commits = git.allCommits(repository, historyLimit);
        List<Branch> branches = git.branches(repository);
        List<CommitFiles> commitFiles = git.commitFilesHistory(repository, historyLimit);

        Map<String, int[]> contributorCounts = new HashMap<>();
        Map<YearMonth, Integer> monthlyCounts = new HashMap<>();
        for (Commit commit : commits) {
            int[] value = contributorCounts.computeIfAbsent(commit.author(), key -> new int[2]);
            value[0]++;
            value[1] = (int) Math.max(value[1], commit.committedAt().getEpochSecond());
            monthlyCounts.merge(YearMonth.from(commit.committedAt().atZone(ZoneOffset.UTC)), 1, Integer::sum);
        }

        List<ContributorActivity> contributors = contributorCounts.entrySet().stream()
                .map(entry -> new ContributorActivity(
                        entry.getKey(),
                        entry.getValue()[0],
                        Instant.ofEpochSecond(entry.getValue()[1])))
                .sorted(Comparator.comparingInt(ContributorActivity::commits).reversed()
                        .thenComparing(ContributorActivity::author))
                .toList();

        List<MonthlyActivity> monthlyActivity = monthlyCounts.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> new MonthlyActivity(entry.getKey().toString(), entry.getValue()))
                .toList();

        Map<String, Integer> fileCounts = new HashMap<>();
        for (CommitFiles commit : commitFiles) {
            commit.files().forEach(file -> fileCounts.merge(file, 1, Integer::sum));
        }
        List<FileRelation> frequentFiles = fileCounts.entrySet().stream()
                .map(entry -> new FileRelation(entry.getKey(), entry.getValue()))
                .sorted(Comparator.comparingInt(FileRelation::coChangeCount).reversed()
                        .thenComparing(FileRelation::file))
                .limit(MAX_FILES)
                .toList();

        String currentBranch = branches.stream()
                .filter(Branch::current)
                .map(Branch::name)
                .findFirst()
                .orElse(null);

        int active = 0;
        int inactive = 0;
        Instant now = Instant.now();
        for (Branch branch : branches) {
            if (branch.name().equals(currentBranch)) {
                active++;
                continue;
            }
            Instant last = git.latestCommit(repository, branch.name()).committedAt();
            boolean isActive = Duration.between(last, now).toDays() <= inactiveDays;
            if (isActive) {
                active++;
            } else {
                inactive++;
            }
        }

        return new RepositoryAnalytics(
                commits.size(),
                branches.size(),
                active,
                inactive,
                contributors,
                monthlyActivity,
                frequentFiles);
    }
}
