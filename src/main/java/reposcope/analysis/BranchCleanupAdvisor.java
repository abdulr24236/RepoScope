package reposcope.analysis;

import reposcope.domain.Branch;
import reposcope.domain.CleanupCandidate;
import reposcope.domain.Commit;
import reposcope.domain.Repository;
import reposcope.git.GitRepositoryClient;

import java.util.ArrayList;
import java.util.List;

/** Produces cleanup advice without deleting anything. */
public final class BranchCleanupAdvisor {

    private final GitRepositoryClient git;

    public BranchCleanupAdvisor(GitRepositoryClient git) {
        this.git = git;
    }

    public List<CleanupCandidate> advise(Repository repository) {
        List<Branch> branches = git.branches(repository);
        String current = branches.stream()
                .filter(Branch::current)
                .map(Branch::name)
                .findFirst()
                .orElse("HEAD");

        List<CleanupCandidate> candidates = new ArrayList<>();
        for (Branch branch : branches) {
            if (branch.current()) {
                candidates.add(new CleanupCandidate(
                        branch.name(), true, false, 0, null, false, "Current branch"));
                continue;
            }

            int uniqueCommits = git.compareBranches(repository, current, branch.name()).ahead();
            Commit latest = git.latestCommit(repository, branch.name());
            boolean merged = branch.merged() || uniqueCommits == 0;
            String reason = merged
                    ? "Already merged into " + current + "; safe to delete"
                    : uniqueCommits + " commit(s) not in " + current + "; keep";

            candidates.add(new CleanupCandidate(
                    branch.name(),
                    false,
                    merged,
                    uniqueCommits,
                    latest.committedAt(),
                    merged,
                    reason));
        }
        return List.copyOf(candidates);
    }
}
