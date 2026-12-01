package reposcope.domain;

import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/** Serializable snapshot of the current workspace. */
public record WorkspaceSnapshot(
        int version,
        Instant savedAt,
        String repositoryPath,
        String currentTab,
        Map<String, String> uiState) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    public static final int CURRENT_VERSION = 1;

    public WorkspaceSnapshot {
        uiState = uiState == null ? new HashMap<>() : new HashMap<>(uiState);
    }
}
