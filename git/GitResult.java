package reposcope.git;

import java.util.List;

/** Result of one Git CLI invocation. */
public record GitResult(List<String> command, int exitCode, String output) {

    public boolean success() {
        return exitCode == 0;
    }
}
