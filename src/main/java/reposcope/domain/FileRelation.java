package reposcope.domain;

/** One related file and how often it changed alongside another file. */
public record FileRelation(String file, int coChangeCount) {
}
