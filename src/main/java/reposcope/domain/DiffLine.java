package reposcope.domain;

/** One line in a unified diff. */
public record DiffLine(Kind kind, String text, int oldLine, int newLine) {

    public enum Kind {
        HEADER,
        CONTEXT,
        ADDED,
        REMOVED
    }
}
