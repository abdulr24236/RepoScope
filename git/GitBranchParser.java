package reposcope.git;

import reposcope.domain.Branch;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Parses {@code git branch --format=...} output. */
public final class GitBranchParser {

    public List<Branch> parse(String branchOutput, String mergedOutput) {
        Set<String> mergedNames = parseMergedNames(mergedOutput);
        List<Branch> branches = new ArrayList<>();

        for (String rawLine : branchOutput.split("\\R")) {
            String line = rawLine.stripTrailing();
            if (line.isBlank()) {
                continue;
            }
            String[] fields = line.split("\\t", -1);
            if (fields.length < 3) {
                continue;
            }
            String name = fields[0].trim();
            boolean current = "*".equals(fields[1].trim());
            String commitId = fields[2].trim();
            branches.add(new Branch(name, current, commitId, mergedNames.contains(name)));
        }
        return List.copyOf(branches);
    }

    private Set<String> parseMergedNames(String mergedOutput) {
        Set<String> names = new java.util.HashSet<>();
        for (String rawLine : mergedOutput.split("\\R")) {
            String line = rawLine.strip();
            if (line.isBlank()) {
                continue;
            }
            if (line.startsWith("* ")) {
                line = line.substring(2);
            }
            names.add(line.strip());
        }
        return names;
    }
}
