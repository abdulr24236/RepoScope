# RepoScope

Java Swing desktop application for managing and analysing local Git repositories.

RepoScope provides:

- open or initialise a local Git repository
- view working-tree/index status; stage, unstage and commit selected files
- view history and colour-coded unified diffs
- create, switch, rename, delete and compare local branches
- start and resolve rebase/cherry-pick conflicts without auto-resolution
- read-only pre-merge risk gauge, cleanup advice and co-change network analysis
- visual commit graph with branch-coloured lanes, HEAD marker, parents, branch labels, merges and commit tooltips
- analytics dashboard with commit/branch counts, contributor activity, monthly activity, a 12-week commit heatmap and frequently modified files
- JDBC/Hibernate synchronisation of repository metadata and commit history
- save and retrieve analysis reports through the database
- save and restore workspace and analysis-session snapshots using Java serialization

Remote operations (clone, push, pull, fetch), pull requests, code review and actual merges are intentionally out of scope.

## Requirements

- Java 25 (Temurin recommended)
- Git on `PATH` (or configure `git.executable` in `application.properties`)
- No system Maven installation is required — use the included Maven Wrapper.

## Build and test

```powershell
.\mvnw.cmd clean test
```

The suite currently runs **23 JUnit tests** and generates a JaCoCo coverage report.

Coverage is verified with:

```powershell
.\mvnw.cmd clean package
```

Tests cover:

- Git status, history, branch, diff and commit-file parsers
- changed line-range extraction from zero-context diffs
- real Git workflows in temporary repositories
- branch create/rename/delete/switch and ahead/behind comparison
- all four diff sources
- cherry-pick and rebase conflict resolve/continue and abort flows
- pre-merge risk, cleanup advice and co-change integration
- commit-graph lane layout with merge parents and branch labels
- graph/analytics integration against real Git history
- Hibernate synchronisation and saved-report retrieval
- snapshot round-trips, plus clear rejection of corrupted or incompatible snapshots

Coverage report: `target/site/jacoco/index.html`.

## Run

```powershell
.\mvnw.cmd exec:java
```

Or build a runnable JAR:

```powershell
.\mvnw.cmd clean package
java -jar target\reposcope-0.1.0-SNAPSHOT.jar
```

A repository can also be opened directly from the command line:

```powershell
java -jar target\reposcope-0.1.0-SNAPSHOT.jar "C:\path\to\repo"
```

## Configuration

`src/main/resources/application.properties` is filtered by Maven from the active profile.

| Profile | Database | Command |
| --- | --- | --- |
| `dev` (default) | H2 in-memory, `jdbc:h2:mem:reposcope;DB_CLOSE_DELAY=-1` | `.\mvnw.cmd test` |
| `sqlserver` | SQL Server on `localhost:1433` | `.\mvnw.cmd test -Psqlserver` |

Override SQL Server values with `-Ddb.url=... -Ddb.username=... -Ddb.password=...` when using the `sqlserver` profile.

## UI walkthrough

The UI uses a shared Nimbus-based theme with a navy/teal header, coloured tab indicators, card-style grouped panels, soft selection colours and accent-coloured charts and commit graph.

The main window has six tabs:

| Tab | Purpose |
| --- | --- |
| **Repository** | Status, staging, commit message and commit history |
| **Branches** | Branch table, create/switch/rename/delete and ahead/behind comparison |
| **Diff** | Source selector, optional path filter and colour-coded unified diff |
| **Operations** | Rebase/cherry-pick launch, conflict list, ours/theirs editor and continue/abort |
| **Analysis** | Merge risk, cleanup advice and file co-change explorer |
| **Insights** | Commit graph, analytics dashboard, database reports and snapshots |

### Insights tab

- **Commit graph** shows commits in branch-coloured lanes with merge links, a HEAD marker, branch labels, hover tooltips and commit details. Selecting a commit lists its changed files; **Cherry-pick selected commit** pre-fills the Operations workflow.
- **Dashboard** summarises commits and branches, plots monthly and contributor activity, renders a 12-week commit-activity heatmap and lists frequently modified files.
- **Analysis** contains a LOW/MEDIUM/HIGH pre-merge risk gauge and a radial co-change network for the selected file.
- **Reports** saves the current analysis text as a database report, lists saved reports and restores their full text. **Sync repository** writes current metadata and history to the configured database.
- **Snapshots** saves/loads a `.ser` workspace snapshot (repository path and active tab) and a `.ser` analysis-session snapshot (branch choices, selected file and generated report text). Corrupted or incompatible files are rejected with a clear message and are never restored.

## Manual smoke test

1. Create a folder with a sample file.
2. Start RepoScope with `.\mvnw.cmd exec:java`.
3. Choose **Repository → Initialize repository** and enter the folder path.
4. In **Repository**, stage the file, enter a message and click **Commit**.
5. In **Branches**, create `feature`, switch to it, edit and commit the file.
6. Switch back, edit and commit the same file differently, then use **Compare** and **Diff → Branches**.
7. In **Operations**, cherry-pick the feature commit, resolve the conflict with the working-copy editor, click **Mark resolved**, then **Continue**.
8. In **Analysis**, assess merge risk, refresh cleanup advice and inspect co-changes.
9. In **Insights → Commit graph**, select the merge/tip commit and confirm parents, branch labels and changed files are shown.
10. In **Insights → Dashboard**, confirm commit and branch counts, the activity charts and the 12-week heatmap.
11. In **Insights → Analysis**, assess merge risk and inspect the risk gauge and co-change network.
12. In **Insights → Reports**, click **Use last analysis**, enter a title and save the report; reload the list and view it.
13. In **Insights → Snapshots**, save a workspace and session snapshot, change the UI, then load both files to restore them.

## Structure

```
src/main/java/reposcope/
  analysis/       Risk, cleanup, co-change, graph and analytics builders
  application/    Application services, listener and workflows
  config/         Runtime configuration loader
  domain/         Records and enums shared by all layers
  git/            Git CLI adapter, runner and output parsers
  persistence/    Hibernate entities, database service and snapshot service
  presentation/   Swing panels and task support
```

## Safety notes

- Git commands are executed with `ProcessBuilder` and argument lists; no shell string is built.
- Branch deletion uses `git branch -d` (safe delete) and always requires a confirmation dialog.
- Rebase/cherry-pick conflicts never auto-resolve; content is written only when **Mark resolved** is clicked.
- Paths selected from Git output are validated to stay inside the repository root.
- All Git failures are surfaced to the UI as error dialogs with the command output.
- Analysis, graph and dashboard features are strictly read-only; they never merge, delete or rewrite history.
- Snapshot loading validates version and required fields before applying any restored state.
