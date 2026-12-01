package reposcope.domain;

/** The semantic type of a file shown in the repository status view. */
public enum ChangeType {
    ADDED,
    MODIFIED,
    DELETED,
    UNTRACKED,
    CONFLICTING
}
