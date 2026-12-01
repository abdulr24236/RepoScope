package reposcope.domain;

import java.time.Instant;

/** A local branch evaluated for safe cleanup. */
public record CleanupCandidate(
        String branch,
        boolean current,
        boolean merged,
        int uniqueCommits,
        Instant lastActivity,
        boolean recommendDelete,
        String reason) {
}
