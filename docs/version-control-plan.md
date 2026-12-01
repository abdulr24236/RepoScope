# RepoScope — Version Control and Collaboration Plan

**Team:** Abdul Rehman and Haider  
**Project:** RepoScope — local Git repository management and analysis  
**Repository:** `reposcope/`  
**Model:** Short-lived feature branches with pull requests into `main`

---

## 1. Purpose

This plan defines how Abdul Rehman and Haider will:

- keep the project in a shared Git repository;
- avoid overwriting each other's work;
- review changes before they reach `main`;
- keep builds and tests stable;
- produce a clean final release for submission.

The workspace is currently **not a Git repository**. The first step is to initialize it and publish it to a shared remote.

---

## 2. Repository rules

### Branches

| Branch | Purpose | Who can push |
| --- | --- | --- |
| `main` | Always buildable and testable; submission-ready | No direct pushes; merge through PR only |
| `feature/<name>` | New functionality | Feature owner |
| `fix/<name>` | Bug fixes | Fix owner |
| `test/<name>` | Test-only changes | Test owner |
| `docs/<name>` | README, manual tests, report notes | Document owner |
| `chore/<name>` | Build, config, cleanup | Assigned owner |

Examples:

```text
feature/empty-repository-handling
fix/branch-delete-confirmation
test/co-change-regression
docs/manual-test-clarifications
chore/gitignore-and-attributes
```

### Remote

Use one shared remote, preferably a **private GitHub repository**:

```text
origin  https://github.com/<owner>/<repo>.git
```

Both team members must have write access. `main` must be protected.

### Protection settings for `main`

In GitHub: **Settings → Branches → Add branch protection rule**

- Require a pull request before merging.
- Require at least **1 approval**.
- Dismiss stale approvals when new commits are pushed.
- Block force pushes.
- Block deletions.
- If CI is added later, require the build check to pass.

---

## 3. One-time setup

Run these commands from the project folder:

```powershell
cd "C:\Users\Abdul Rehman\OneDrive\Desktop\SCD_PROJECT\reposcope"
git init -b main
git add .
git commit -m "chore: import RepoScope project"
git remote add origin https://github.com/<owner>/<repo>.git
git push -u origin main
```

If `git init -b main` is not supported by the installed Git version:

```powershell
git init
git add .
git commit -m "chore: import RepoScope project"
git branch -M main
git remote add origin https://github.com/<owner>/<repo>.git
git push -u origin main
```

Then:

1. Invite Haider as a collaborator.
2. Haider accepts the invitation.
3. Haider clones the repository:

```powershell
git clone https://github.com/<owner>/<repo>.git
cd reposcope
```

### Already-created ignore files

The project includes:

- `.gitignore` — excludes `target/`, snapshots, logs, IDE files and local screenshots.
- `.gitattributes` — keeps line endings consistent across Windows and other systems.

Do not remove these files.

---

## 4. Daily workflow

Both team members follow the same sequence.

### Start a task

```powershell
git switch main
git pull --rebase origin main
git switch -c feature/short-task-name
```

### Work and test

```powershell
.\mvnw.cmd clean test
```

Before opening a pull request, run the full package build:

```powershell
.\mvnw.cmd clean package
```

### Commit

```powershell
git add .
git commit -m "feat(analysis): add empty co-change explanation"
git push -u origin HEAD
```

### Open a pull request

- Base branch: `main`
- Compare branch: your feature branch
- Request review from the other team member.
- Describe:
  - what changed;
  - why it changed;
  - how it was tested;
  - which manual test case was affected.

### Review and merge

- Reviewer checks the pull request.
- Author fixes review comments.
- Merge with **Squash and merge**.
- Delete the feature branch after merging.

### Update local `main`

```powershell
git switch main
git pull --rebase origin main
```

---

## 5. Commit message convention

Use short, consistent messages:

```text
feat:     new user-visible functionality
fix:      bug fix
test:     JUnit or manual test changes
docs:     README, report notes, test documentation
refactor: code restructuring without behaviour change
build:    Maven, dependencies, packaging
chore:    repository setup and cleanup
```

Examples:

```text
feat(ui): add themed commit graph colours
fix(git): handle repositories with no commits
test(service): cover empty repository analytics
docs(manual): clarify branch diff steps
build: add shaded runnable JAR
chore: add .gitignore and .gitattributes
```

Rules:

- One logical change per commit.
- Do not commit generated files.
- Do not mix formatting-only changes with behaviour changes.
- Reference the requirement or test case where useful.

---

## 6. File ownership split

The source and documentation are split approximately **60% Abdul Rehman / 40% Haider** by line count. Both members commit directly to `main` for this initial import, then use feature branches for later changes.

### Abdul Rehman — 60%

```text
.gitignore
.gitattributes
README.md
pom.xml
mvnw
mvnw.cmd
.mvn/
src/main/java/reposcope/application/
src/main/java/reposcope/config/
src/main/java/reposcope/presentation/
src/main/resources/application.properties
src/test/java/reposcope/application/
docs/version-control-plan.md
```

### Haider — 40%

```text
src/main/java/reposcope/git/
src/main/java/reposcope/analysis/
src/main/java/reposcope/domain/
src/main/java/reposcope/persistence/
src/test/java/reposcope/git/
src/test/java/reposcope/analysis/
src/test/java/reposcope/persistence/
docs/manual-test-cases.md
```

### Git commands for Abdul Rehman

```powershell
git add .gitignore .gitattributes README.md pom.xml mvnw mvnw.cmd .mvn
git add src/main/java/reposcope/application src/main/java/reposcope/config
git add src/main/java/reposcope/presentation src/main/resources
git add src/test/java/reposcope/application docs/version-control-plan.md
git status --short
git commit -m "feat: add UI, application, build and project documentation"
git push -u origin main
```

### Git commands for Haider

```powershell
git add src/main/java/reposcope/git src/main/java/reposcope/analysis
git add src/main/java/reposcope/domain src/main/java/reposcope/persistence
git add src/test/java/reposcope/git src/test/java/reposcope/analysis
git add src/test/java/reposcope/persistence docs/manual-test-cases.md
git status --short
git commit -m "feat: add Git, domain, analysis and persistence layers"
git push origin main
```

### Manual test ownership

- **Abdul Rehman:** TC-01, TC-02, TC-05, TC-06, TC-08
- **Haider:** TC-03, TC-04, TC-07
- Both sign off the result summary in `docs/manual-test-cases.md`.

---

## 7. Milestone and release plan

Because the feature set is already implemented, treat the current state as the release candidate and use tags for the final submission.

| Milestone | Content | Tag |
| --- | --- | --- |
| M0 | Shared repository, `.gitignore`, initial import | — |
| M1 | Core repository operations and history | `v0.1.0` |
| M2 | Branches, diffs and conflict workflow | `v0.2.0` |
| M3 | Analysis, risk and co-change | `v0.3.0` |
| M4 | Commit graph, dashboard, persistence, snapshots | `v0.4.0` |
| M5 | UI polish, manual tests, final report | `v1.0.0` |

For the current state:

```powershell
git tag -a v1.0.0-rc1 -m "RepoScope release candidate"
git push origin v1.0.0-rc1
```

After the final manual test and report check:

```powershell
git tag -a v1.0.0 -m "RepoScope final submission"
git push origin v1.0.0
```

Release checklist:

- `.\mvnw.cmd clean package` passes.
- All JUnit tests pass.
- Manual test cases are complete.
- README run instructions are current.
- Shaded JAR exists.
- Final PDF is present.
- No generated files are committed.

---

## 8. Conflict prevention

To avoid editing the same file at the same time:

- Check the task board before starting.
- Announce which layer you are changing:
  - `git/` and `analysis/` — Haider
  - `presentation/` and `persistence/` — Abdul Rehman
- Keep pull requests small.
- Rebase on `main` before opening a pull request.
- Do not leave a feature branch open for several days.

If both people must touch the same file:

1. Agree who makes the first change.
2. Merge that change to `main`.
3. The other person pulls `main` and rebases before editing.

---

## 9. Conflict resolution protocol

If Git reports a conflict on a feature branch:

```powershell
git fetch origin
git rebase origin/main
```

Resolve each file, then:

```powershell
git add <resolved-file>
git rebase --continue
```

Run the tests again:

```powershell
.\mvnw.cmd clean test
```

Push the updated branch:

```powershell
git push --force-with-lease
```

Rules:

- Use `--force-with-lease` only on your own feature branch.
- Never force-push `main`.
- Ask the other person to review the resolved conflict before merging.

---

## 10. Pull request review checklist

The reviewer confirms:

- The change matches its description.
- The project builds with `.\mvnw.cmd clean package`.
- All JUnit tests pass.
- New behaviour has a test or a manual test note.
- No `target/`, `.ser`, log or IDE files are included.
- Public classes have JavaDoc where appropriate.
- Git commands still use `ProcessBuilder` argument lists, not shell strings.
- Analysis features remain read-only.
- Conflicts are never auto-resolved.
- No out-of-scope features were added:
  - clone
  - push
  - pull
  - fetch
  - pull requests
  - code review
  - actual merge
  - non-Git VCS.

---

## 11. Definition of Done

A task is done only when:

- code compiles;
- tests pass;
- documentation or manual test notes are updated;
- the change is reviewed;
- the pull request is merged into `main`;
- the feature branch is deleted;
- `main` is still runnable.

---

## 12. What not to commit

Never commit:

```text
target/
*.ser
*.log
.idea/
.vscode/
*.iml
local test repositories
database credentials
temporary screenshots
```

The `.gitignore` already covers the normal cases. If a generated file appears in `git status`, stop and check why before adding it.

---

## 13. Communication routine

- **Daily start:** pull `main`, check open pull requests, confirm today's task.
- **Before coding:** create a branch.
- **Before review:** run the full build.
- **Review target:** within 24 hours.
- **Blocked:** message the other person with the branch name and exact error.
- **End of day:** push your branch and open a draft pull request if the work is incomplete.

---

## 14. Final handoff

Before sending the project to the teammate or submitting:

```powershell
.\mvnw.cmd clean package
```

Create a clean shareable archive containing:

```text
RepoScope/
  src/
  docs/
  pom.xml
  mvnw
  mvnw.cmd
  .mvn/
  README.md
  .gitignore
  .gitattributes
  target/reposcope-0.1.0-SNAPSHOT.jar
```

Do not include `target/classes`, test reports or coverage output.

Record the archive checksum:

```powershell
Get-FileHash -Algorithm SHA256 .\G04_RepoScope_Project.zip
```

Send the ZIP, checksum and run instructions together.

---

## 15. Quick command reference

```powershell
# update main
git switch main
git pull --rebase origin main

# start work
git switch -c feature/task-name

# check state
git status
git diff

# test and build
.\mvnw.cmd clean test
.\mvnw.cmd clean package

# commit and push
git add .
git commit -m "feat(scope): short description"
git push -u origin HEAD

# rebase on latest main
git fetch origin
git rebase origin/main

# tag a release
git tag -a v1.0.0 -m "RepoScope final submission"
git push origin v1.0.0
```
