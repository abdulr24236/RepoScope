package reposcope.domain;

/** Long-running Git operation tracked by RepoScope. */
public enum GitOperation {
    NONE,
    REBASE,
    CHERRY_PICK
}
