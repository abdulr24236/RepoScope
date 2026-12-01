package reposcope.domain;

import java.nio.file.Path;

/** A local repository opened or initialized by RepoScope. */
public record Repository(String name, Path path) {
}
