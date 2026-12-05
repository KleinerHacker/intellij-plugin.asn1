---
name: git and GitHub
---

# GIT

* All changes are made through GIT:
    * Rename / move: `git mv`
    * Delete: `git rm`
    * Create: add with `git add` after creation
* `git add` for every new or modified file MUST happen in the SAME turn as the change that produced it -
  NEVER deferred to "later" or left for the user to notice
    * Before reporting ANY task, sub-task or build as done, run `git status` first and stage every file it
      touched - this check is itself a mandatory part of "done", not an optional cleanup step
    * Applies equally to files written by a delegated agent/subagent: the orchestrating session stages them
      once the agent reports back, the delegation does not transfer this duty away
    * Add files by explicit path (`git add <file> ...`); NEVER `git add -A` or `git add .`
* Commits, pushes, pulls or any other actions communicating with the Git server MUST NEVER be invoked.
    * Should it be required, the user MUST be asked
* Plans (`.claude/plans`) MUST be added to GIT like any other file
    * An implementation plan has no status file, only the Feature Plan has one (it is added as well)
    * If a plan file ends up written outside the repository (e.g. the harness defaulting to a global, not
      project-local, `.claude/plans` directory), copy its content into the project-local `.claude/plans`
      directory and `git add` that copy - fix it, do not just flag the mismatch to the user and move on

## Target Environment

* GitHub MUST be used
* All files around GitHub reside in `.github`
* For deeper structural changes the pipelines in `.github` MUST be checked and adjusted if necessary
    * For the required job structure of `ci.yml` and `release.yml` use the skill `github-pipeline`
