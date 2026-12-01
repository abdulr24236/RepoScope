package reposcope.git;

import reposcope.domain.ChangeType;
import reposcope.domain.FileChange;
import reposcope.domain.RepositoryStatus;

import java.util.ArrayList;
import java.util.List;

/** Parses {@code git status --porcelain=v1 --branch} output. */
public final class GitStatusParser {

    public RepositoryStatus parse(String output) {
        String branch = "HEAD";
        List<FileChange> changes = new ArrayList<>();

        for (String rawLine : output.split("\\R")) {
            String line = rawLine.stripTrailing();
            if (line.isEmpty()) {
                continue;
            }
            if (line.startsWith("## ")) {
                branch = parseBranch(line.substring(3));
                continue;
            }
            if (line.length() < 4) {
                continue;
            }

            char indexStatus = line.charAt(0);
            char worktreeStatus = line.charAt(1);
            String pathText = line.substring(3);
            pathText = stripRenameTarget(pathText);

            if (indexStatus == '?' && worktreeStatus == '?') {
                changes.add(new FileChange(pathText, ChangeType.UNTRACKED, false));
            } else if (isConflict(indexStatus, worktreeStatus)) {
                changes.add(new FileChange(pathText, ChangeType.CONFLICTING, false));
            } else if (indexStatus != ' ' && indexStatus != '?') {
                changes.add(new FileChange(pathText, typeOf(indexStatus), true));
            } else if (worktreeStatus != ' ' && worktreeStatus != '?') {
                changes.add(new FileChange(pathText, typeOf(worktreeStatus), false));
            }
        }

        return new RepositoryStatus(branch, changes);
    }

    private String parseBranch(String header) {
        String value = header;
        int tracking = value.indexOf("...");
        if (tracking >= 0) {
            value = value.substring(0, tracking);
        }
        int state = value.indexOf(" [");
        if (state >= 0) {
            value = value.substring(0, state);
        }
        String prefix = "No commits yet on ";
        if (value.startsWith(prefix)) {
            value = value.substring(prefix.length());
        }
        return value.isBlank() ? "HEAD" : value;
    }

    private String stripRenameTarget(String pathText) {
        int arrow = pathText.indexOf(" -> ");
        return arrow >= 0 ? pathText.substring(arrow + 4) : pathText;
    }

    private boolean isConflict(char indexStatus, char worktreeStatus) {
        return indexStatus == 'U' || worktreeStatus == 'U'
                || (indexStatus == 'A' && worktreeStatus == 'A')
                || (indexStatus == 'D' && worktreeStatus == 'D');
    }

    private ChangeType typeOf(char code) {
        return switch (code) {
            case 'A', 'C' -> ChangeType.ADDED;
            case 'D' -> ChangeType.DELETED;
            default -> ChangeType.MODIFIED;
        };
    }
}
