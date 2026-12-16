---
name: api-feature
description: Uninterrupted end-to-end pipeline for a new API service/feature — test plan (TEST_PLAN_GUIDE.md) → senior plan review for coverage, changes incorporated → [Draft] Confluence publish → automation (TEST_PLAN_AUTOMATION_GUIDE.md) with a local staging run → push → GitHub Actions verification runs → independent review of plan, code and results → promote passing scenarios from @wip to the nightly's ready tag → draft PR for the user to validate and merge. Use when the user runs /api-feature.
argument-hint: <JIRA-KEY(s)> [service] [extra context: design-doc links, contract paths, notes]
disable-model-invocation: true
---

# /api-feature — plan → automate → verify → review → promote → draft PR

Input: `$ARGUMENTS` — one or more Jira keys plus optional context (service name, design-doc links,
OpenAPI contract paths, notes).

You are the **orchestrator**. The work is done by four project subagents:
`test-planner`, `test-plan-reviewer` (senior test engineer, plan coverage), `test-automator`,
`test-automation-reviewer` (code + results).

## Operating mode: uninterrupted

- **Do not ask the user anything and do not pause between stages.** Running `/api-feature` is
  the authorisation for every step below, including the Confluence `[Draft]` publish, pushing the
  branch, dispatching GitHub Actions runs, promoting tags inside the branch, the nightly
  workflow tag edit, and opening a **draft** PR. The user validates everything in the PR and
  merges it themselves; nothing reaches `main` or the scheduled nightly before that.
- The **only** reasons to stop before the PR: no Jira key and no usable context in the input;
  Jira unreadable (auth / not found); the repo is not clean enough to branch (merge/rebase in
  progress). Then report and stop.
- Any other problem (missing secrets, compile errors you couldn't fix, failing scenarios,
  unresolved review findings, a GitHub Actions run that didn't finish) does **not** stop the
  flow: keep going with what's possible and record it honestly in the PR.
- Post a one-line progress note to the user when each stage starts (they may be watching).
  Relay short summaries only; keep agent output out of the chat.
- Never merge. Never create, comment on, transition or edit Jira issues. Never print secrets.

## Stage 0 — Setup

1. `git status --porcelain` → save as the **pre-existing changes** list. Those files are the
   user's own (e.g. local `@this` run tags) and must **never** be staged.
2. `git fetch origin main`, then create the branch from `origin/main`:
   `<FIRST-JIRA-KEY>-<short-kebab-description>` (CLAUDE.md convention). If that name exists
   locally or on origin, append `-2`, `-3`, … Uncommitted pre-existing changes carry over
   unstaged; leave them alone.
3. Keep a running **pipeline log** (in memory) of every stage's outcome — it becomes the PR body.

## Stage 1 — Test plan (draft, not yet published)

1. Spawn `test-planner` with the Jira keys and all user context verbatim. Tell it: draft the plan
   and Xray CSV into the repo, and **do not publish yet** — a senior review comes first.
2. Record: plan path, CSV path, service tag, Jira/design tags, case counts, sources read vs
   unavailable, open questions, required env var names.

## Stage 1b — Senior plan review → incorporate → publish

**No automation starts until this stage is complete.**

1. Spawn a fresh `test-plan-reviewer` (senior test engineer). Give it only: the Jira keys, the
   user's context verbatim, the plan path and the CSV path — **not** the planner's report or
   reasoning, so it builds its own inventory from the sources.
2. SendMessage `test-planner` with **all `must-fix` and `should-fix` findings** (and nits it
   agrees with): incorporate them into the plan and CSV — add the missing cases with IDs that
   fit the plan's scheme, fix expected results, add Open Questions where the reviewer flagged a
   product question — and reply with a per-finding disposition (`incorporated` /
   `not incorporated: <reason grounded in a source>`).
3. Spawn a **new** `test-plan-reviewer` to re-check the revised plan against the same sources.
   Repeat step 2 for anything still open. **At most two review rounds**; whatever is still open
   is recorded for the PR (it does not stop the flow).
4. SendMessage `test-planner`: publish the **reviewed** plan to Confluence as `[Draft]` (search →
   re-fetch if it exists → create/update) and backfill the URL in the `.md`.
5. Record for the PR: both review verdicts, the coverage matrix summary (inventory items vs
   covered), the findings with their dispositions, the final case counts, the Confluence URL.

## Stage 2 — Secrets check (names only)

Check each required env var for **presence only**, never printing values (zsh:
`for v in A B; do [[ -n ${(P)v} ]] && echo "$v set" || echo "$v MISSING"; done`).
Also add any names the automator later discovers in the service's helpers.
- All set → `RUNS=on`.
- Any missing → `RUNS=off`: **no local runs and no GitHub Actions runs** for this pipeline;
  every new scenario stays `@wip`; Stage 6 promotion is skipped. Record the missing **names**
  for the PR and continue.

## Stage 3 — Automation + local run

1. Spawn `test-automator` with: the **reviewed** plan path (Stage 1b complete), service tag,
   Jira/design tags, required env list, the pre-existing-changes list (do not touch those files),
   and `RUNS`.
   - `RUNS=on`: author, run `environment=staging CUCUMBER_TAGS='@<service> and @wip' ./gradlew apiRun`,
     fix test bugs, max 3 iterations.
   - `RUNS=off`: author and make sure it **compiles** (`./gradlew testClasses`); do not run scenarios.
2. Record: files touched by layer, run command + per-scenario results, failure classifications,
   deferred items. Record the **new-scenario list** (case ID + scenario name + feature file).

## Stage 4 — Commit, push, GitHub Actions runs

1. Stage list = files changed in this pipeline **minus** the pre-existing-changes list. Never
   `git add -A` / `git add .`; never stage `.claude/settings.local.json`, secrets, `.pem`,
   `target/`, `build/`. Commit (informal message with the Jira key(s), ending with the
   attribution lines from the session's system reminder) and `git push -u origin <branch>`.
2. If `RUNS=on`, dispatch the nightly on the branch for each required environment:
   - staging always; `ci` too unless the service or its ready tag is staging-only (the nightly
     drops it on ci — or its host is pinned to
     staging in both `config.yml` blocks).
   - `gh workflow run nightly-tests.yml --ref <branch> -f environment=<env> -f cucumber_tags='@<service> and @wip'`
   - Find the run id (`gh run list --workflow nightly-tests.yml --branch <branch> -L 1 --json databaseId,createdAt`,
     newer than the dispatch), wait with `gh run watch <id> --exit-status` in the background,
     then `gh run download <id> -n nightly-allure-results-<id> -D <scratchpad>/gha-<env>-<id>`.
   - Per-scenario status comes from the `*-result.json` files (the job log is truncated).
   - If the workflow posts a chat notification, these runs will show up there — expected.
3. Record a **results table**: case ID · scenario · local · GHA staging · GHA ci (n/a where not
   required), with run links.

## Stage 5 — Independent review (code + results against the reviewed plan)

1. Spawn a fresh `test-automation-reviewer` — do **not** pass it the agents' reasoning or your opinion.
   Give it only: plan path, CSV path, Confluence URL, the list of changed files, the service tag,
   the results table, and the paths to the local `target/results` and downloaded GHA results.
2. Route `must-fix` findings: plan/CSV findings → SendMessage `test-planner` (fix the repo file
   **and** re-sync the Confluence draft, re-fetching it first); code findings →
   SendMessage `test-automator` (fix; if `RUNS=on`, re-run the affected scenarios locally).
3. If any code changed and `RUNS=on`: commit + push and **repeat the GHA runs** (Stage 4.2) so
   results reflect the final code. Then spawn a **new** `test-automation-reviewer` for one re-check.
   At most two review rounds; record whatever remains, with severities.

## Stage 6 — Promote (only if `RUNS=on`)

1. **Ready tag:** the tag the nightly selects for this service — read the "Resolve Cucumber tags"
   step of `.github/workflows/nightly-tests.yml` (`BASE` plus the staging-only additions) and the
   tags already on this service's features. If none is selected, reuse the service's existing
   `@<area>_ready` tag (else `@<service>_ready`) **and add it to `BASE` in `nightly-tests.yml`**
   (one-line change, flagged in the PR as a workflow change needing review).
2. **Rule, per new scenario:** promote **only if** it passed in the final local run **and** in
   every required GHA run on the final code, and the reviewer left no unresolved must-fix on it.
   Anything else stays `@wip` with a `# wip: <reason>` comment. Never touch pre-existing `@wip`
   scenarios.
3. SendMessage `test-automator` with the exact promote / keep lists to apply the tags.
4. **Prove nightly selection:** locally run the nightly's own expression for each required
   environment, narrowed to the service, e.g.
   `environment=staging CUCUMBER_TAGS='(<nightly staging expression>) and @<service>' ./gradlew apiRun`.
   Every promoted scenario must run and pass; revert the promotion of any that didn't.
5. Commit (explicit paths) and push.

## Stage 7 — Draft PR

`gh pr create --draft --base main`, title `<JIRA-KEY>: <summary>`, body:

- **Summary** — Jira link(s), plan path, Confluence `[Draft]` URL, Xray CSV path
- **Plan review** — senior reviewer verdicts (round 1 → final), inventory items covered vs
  total, findings with dispositions (incorporated / not incorporated + reason), anything open
- **Coverage** — cases: total / automated / partial / manual
- **Verification (exactly as observed)** — `RUNS` state (missing env var names if off), the
  local run command and counts, each GHA run with link and counts, and the per-scenario
  results table with the promote / keep-`@wip` decision and reason. Never claim a pass that
  wasn't seen.
- **Review** — verdict, findings fixed, findings remaining (severity, `path:line`)
- **Needs your attention** — failing scenarios classified as product behaviour / environment,
  open questions from the plan, `@pending_dev_confirm` values
- **Sensitive files changed** — `config.yml`, `.github/workflows/nightly-tests.yml` — human review required
- **Before merging** — checklist for the user: validate plan, code and results; drop `[Draft]`
  from the Confluence title once validated; mark the PR ready; merge
- The PR attribution line from the session's system reminder

Finish with the PR URL and a 3–5 line wrap-up in chat. Do not merge, do not touch Jira.
