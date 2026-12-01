package reposcope.persistence;

import reposcope.domain.AnalysisSessionSnapshot;
import reposcope.domain.WorkspaceSnapshot;

import java.io.IOException;
import java.io.InvalidClassException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/** Reads and writes validated Java-serialized snapshots. */
public final class SnapshotService {

    public void saveWorkspace(Path path, WorkspaceSnapshot snapshot) {
        requireSnapshot(snapshot);
        write(path, snapshot, "workspace");
    }

    public WorkspaceSnapshot loadWorkspace(Path path) {
        Object value = read(path, "workspace");
        if (!(value instanceof WorkspaceSnapshot snapshot)) {
            throw new SnapshotException("The file is not a RepoScope workspace snapshot.");
        }
        if (snapshot.version() != WorkspaceSnapshot.CURRENT_VERSION
                || snapshot.savedAt() == null
                || snapshot.currentTab() == null
                || snapshot.repositoryPath() == null
                || snapshot.uiState() == null) {
            throw new SnapshotException("The workspace snapshot is incomplete or uses an unsupported version.");
        }
        return snapshot;
    }

    public void saveAnalysisSession(Path path, AnalysisSessionSnapshot snapshot) {
        requireSnapshot(snapshot);
        write(path, snapshot, "analysis session");
    }

    public AnalysisSessionSnapshot loadAnalysisSession(Path path) {
        Object value = read(path, "analysis session");
        if (!(value instanceof AnalysisSessionSnapshot snapshot)) {
            throw new SnapshotException("The file is not a RepoScope analysis-session snapshot.");
        }
        if (snapshot.version() != AnalysisSessionSnapshot.CURRENT_VERSION
                || snapshot.savedAt() == null
                || snapshot.baseBranch() == null
                || snapshot.compareBranch() == null
                || snapshot.selectedFile() == null) {
            throw new SnapshotException("The analysis session is incomplete or uses an unsupported version.");
        }
        return snapshot;
    }

    private void requireSnapshot(Object snapshot) {
        if (snapshot == null) {
            throw new IllegalArgumentException("Snapshot must not be null");
        }
    }

    private void write(Path path, Object snapshot, String label) {
        if (path == null) {
            throw new IllegalArgumentException("Snapshot path must not be null");
        }
        try {
            Path parent = path.toAbsolutePath().normalize().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            try (ObjectOutputStream out = new ObjectOutputStream(Files.newOutputStream(path))) {
                out.writeObject(snapshot);
            }
        } catch (IOException e) {
            throw new SnapshotException("Could not save " + label + " snapshot: " + e.getMessage(), e);
        }
    }

    private Object read(Path path, String label) {
        if (path == null || !Files.isRegularFile(path)) {
            throw new SnapshotException("The " + label + " snapshot file does not exist.");
        }
        try (ObjectInputStream in = new ObjectInputStream(Files.newInputStream(path))) {
            return in.readObject();
        } catch (InvalidClassException e) {
            throw new SnapshotException(
                    "The " + label + " snapshot is incompatible with this version of RepoScope.", e);
        } catch (IOException | ClassNotFoundException | ClassCastException e) {
            throw new SnapshotException("Could not read " + label + " snapshot: " + e.getMessage(), e);
        }
    }
}
