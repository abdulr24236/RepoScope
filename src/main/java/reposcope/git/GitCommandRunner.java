package reposcope.git;

import reposcope.config.AppConfig;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Executes the Git CLI with an argument list. No shell string is ever built.
 */
public final class GitCommandRunner {

    private final String gitExecutable;

    public GitCommandRunner() {
        this(AppConfig.get().gitExecutable());
    }

    public GitCommandRunner(String gitExecutable) {
        if (gitExecutable == null || gitExecutable.isBlank()) {
            throw new IllegalArgumentException("gitExecutable must not be blank");
        }
        this.gitExecutable = gitExecutable;
    }

    public GitResult execute(Path workingDirectory, String... arguments) {
        return execute(workingDirectory, List.of(arguments));
    }

    public GitResult execute(Path workingDirectory, List<String> arguments) {
        List<String> command = new ArrayList<>();
        command.add(gitExecutable);
        command.addAll(arguments);

        try {
            ProcessBuilder builder = new ProcessBuilder(command);
            builder.directory(workingDirectory.toFile());
            builder.redirectErrorStream(true);
            builder.environment().put("GIT_EDITOR", "true");
            builder.environment().put("GIT_SEQUENCE_EDITOR", "true");
            builder.environment().put("GIT_TERMINAL_PROMPT", "0");

            Process process = builder.start();
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            int exitCode = process.waitFor();
            return new GitResult(List.copyOf(command), exitCode, output);
        } catch (IOException e) {
            throw new GitCommandException("Could not start Git command: " + String.join(" ", command), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new GitCommandException("Git command was interrupted: " + String.join(" ", command), e);
        }
    }

    public GitResult executeChecked(Path workingDirectory, String... arguments) {
        return executeChecked(workingDirectory, List.of(arguments));
    }

    public GitResult executeChecked(Path workingDirectory, List<String> arguments) {
        GitResult result = execute(workingDirectory, arguments);
        if (!result.success()) {
            String detail = result.output().isBlank() ? "no output" : result.output().trim();
            throw new GitCommandException(
                    "Git command failed (exit " + result.exitCode() + "): "
                            + String.join(" ", result.command()) + "\n" + detail);
        }
        return result;
    }
}
