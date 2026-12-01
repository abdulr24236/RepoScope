package reposcope.domain;

/** A local branch shown in the branch manager. */
public record Branch(String name, boolean current, String commitId, boolean merged) {
}
