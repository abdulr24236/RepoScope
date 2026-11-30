package reposcope.application;

import reposcope.domain.Repository;

/** Observer callback for repository state changes and user-facing status messages. */
public interface RepositoryListener {

    default void repositoryChanged(Repository repository) {
        // Optional override.
    }

    default void statusMessage(String message) {
        // Optional override.
    }
}
