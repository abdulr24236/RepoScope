package reposcope.domain;

import java.util.List;

/** State of a rebase or cherry-pick, including any conflicting files. */
public record OperationStatus(
        GitOperation type,
        boolean inProgress,
        List<String> conflictingFiles,
        String message) {

    public OperationStatus {
        conflictingFiles = List.copyOf(conflictingFiles);
    }

    public static OperationStatus idle() {
        return new OperationStatus(GitOperation.NONE, false, List.of(), "No operation in progress");
    }

    public OperationStatus withMessage(String newMessage) {
        return new OperationStatus(type, inProgress, conflictingFiles, newMessage);
    }
}
