package reposcope.analysis;

import reposcope.domain.CoChangeResult;
import reposcope.domain.CommitFiles;
import reposcope.domain.FileRelation;
import reposcope.domain.Repository;
import reposcope.git.GitRepositoryClient;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Finds files that repeatedly change in the same commits as a selected file. */
public final class CoChangeAnalyzer {

    private final GitRepositoryClient git;

    public CoChangeAnalyzer(GitRepositoryClient git) {
        this.git = git;
    }

    public CoChangeResult analyze(Repository repository, String selectedFile, int maxRelatedFiles) {
        String target = normalize(selectedFile);
        List<CommitFiles> commits = git.commitFilesHistory(repository, 500);
        Map<String, Integer> counts = new HashMap<>();
        int analyzed = 0;

        for (CommitFiles commit : commits) {
            List<String> files = commit.files().stream().map(CoChangeAnalyzer::normalize).toList();
            if (!files.contains(target)) {
                continue;
            }
            analyzed++;
            for (String file : files) {
                if (!file.equals(target)) {
                    counts.merge(file, 1, Integer::sum);
                }
            }
        }

        int limit = Math.max(1, maxRelatedFiles);
        List<FileRelation> related = counts.entrySet().stream()
                .map(entry -> new FileRelation(entry.getKey(), entry.getValue()))
                .sorted(Comparator.comparingInt(FileRelation::coChangeCount).reversed()
                        .thenComparing(FileRelation::file))
                .limit(limit)
                .toList();

        return new CoChangeResult(target, analyzed, related);
    }

    /** Distinct files seen in recent history, sorted for UI selection. */
    public List<String> knownFiles(Repository repository) {
        Set<String> files = new LinkedHashSet<>();
        for (CommitFiles commit : git.commitFilesHistory(repository, 500)) {
            commit.files().stream()
                    .map(CoChangeAnalyzer::normalize)
                    .forEach(files::add);
        }
        return new ArrayList<>(files.stream().sorted().toList());
    }

    private static String normalize(String path) {
        return path == null ? "" : path.strip().replace('\\', '/');
    }
}
