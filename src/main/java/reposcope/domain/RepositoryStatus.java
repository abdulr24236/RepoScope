package reposcope.domain;

import java.util.List;

/** Current branch and all visible working-tree/index changes. */
public record RepositoryStatus(String currentBranch, List<FileChange> changes) {

    public RepositoryStatus {
        changes = List.copyOf(changes);
    }

    public List<FileChange> staged() {
        return changes.stream().filter(FileChange::staged).toList();
    }

    public List<FileChange> unstaged() {
        return changes.stream().filter(change -> !change.staged() && change.type() != ChangeType.UNTRACKED).toList();
    }

    public List<FileChange> untracked() {
        return changes.stream().filter(change -> change.type() == ChangeType.UNTRACKED).toList();
    }

    public List<FileChange> conflicting() {
        return changes.stream().filter(change -> change.type() == ChangeType.CONFLICTING).toList();
    }
}
