package reposcope.domain;

/** One entry in the working-tree/index status. The path is exactly as Git reports it. */
public record FileChange(String path, ChangeType type, boolean staged) {
}
