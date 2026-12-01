package reposcope.git;

/** Thrown when a Git command exits with a non-zero code or cannot be started. */
public class GitCommandException extends RuntimeException {

    public GitCommandException(String message) {
        super(message);
    }

    public GitCommandException(String message, Throwable cause) {
        super(message, cause);
    }
}
