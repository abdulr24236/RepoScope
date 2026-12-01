package reposcope.domain;

/**ours/theirs/working-copy content for one conflicting file. */
public record ConflictContent(String path, String ours, String theirs, String workingCopy) {
}
