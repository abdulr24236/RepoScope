package reposcope.persistence;

/** Signals a corrupted, incompatible or incomplete serialized snapshot. */
public final class SnapshotException extends RuntimeException {

    public SnapshotException(String message) {
        super(message);
    }

    public SnapshotException(String message, Throwable cause) {
        super(message, cause);
    }
}
