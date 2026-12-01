package reposcope.domain;

/** Commit count for one calendar month, keyed as {@code yyyy-MM}. */
public record MonthlyActivity(String month, int commits) {
}
