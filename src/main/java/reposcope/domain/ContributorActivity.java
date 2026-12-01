package reposcope.domain;

import java.time.Instant;

/** Commit count and most recent activity for one contributor. */
public record ContributorActivity(String author, int commits, Instant lastActivity) {
}
