package reposcope.domain;

/** Inclusive line range changed on one side of a diff. */
public record LineRange(int start, int end) {

    public boolean overlaps(LineRange other) {
        return start <= other.end && other.start <= end;
    }
}
