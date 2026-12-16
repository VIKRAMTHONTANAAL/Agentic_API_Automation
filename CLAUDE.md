# CLAUDE.md — agentic_api_automation

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this repo is
A Cucumber / REST Assured API test framework with an AI-assisted delivery pipeline: test plan →
senior plan review → automation → verification → independent review → promotion → draft PR.
It ships with one sample service (`users`, against the public JSONPlaceholder API).
Full context: `README.md`, `AUTOMATION_GUIDE.md`, `TEST_PLAN_GUIDE.md`, `TEST_PLAN_AUTOMATION_GUIDE.md`.

## Build & test
```bash
environment=staging CUCUMBER_TAGS='@sample_users' ./gradlew apiRun     # run one service
environment=staging CUCUMBER_TAGS='(@regression or @sample_ready) and not @wip and not @not-automated' ./gradlew apiRun   # nightly selection
./gradlew testClasses                                                  # compile only
open target/api-report/index.html                                      # Allure report
```
- No separate build/lint step — `apiRun` compiles and runs.
- `threads=N` env var enables parallel scenario execution.
- The HTML report is best-effort: without the `allure` CLI on PATH it is skipped and raw results
  stay in `target/results`. A missing report is not a failure.
- Gradle 8.4 only *runs* on JDK ≤ 20. If your default JDK is newer, launch with JDK 17
  (`JAVA_HOME=$(/usr/libexec/java_home -v 17) ./gradlew …`). The test JVM always uses the JDK 17
  toolchain. Never set `org.gradle.java.home` in a committed `gradle.properties`.

## Conventions
- Branches: `PROJ-####-short-kebab-description`
- Commit messages: informal, include the ticket key when the commit closes a ticket
- Secrets: env vars first (`utils.RequiredEnv`), then the selected environment's `config.yml`
  `secrets:` block as fallback; never hard-code or commit real secrets (leave YAML values blank).
- No new dependencies without discussion.
- **Layout is inverted**: service step definitions, helpers and hooks live under
  `src/main/java/api_stack/`, not under `src/test`. Shared framework code lives in sibling
  packages under `src/main/java` (`client/`, `utils/`, `deserializers/`, `hooks/`).
  `src/test/java` holds only the Cucumber runner; `src/test/resources` holds features, data,
  schemas and `allure.properties`.

## Landmines
- **Both `staging:` and `ci:` blocks under `environments:` in `config.yml`** must be updated
  together — a missing `ci:` entry silently breaks CI runs.
- **Always set `environment=` explicitly** — it selects the config block (default `staging`).
- **Boolean/integer placeholders in `request_payload.json` must be quoted** (`"{{userId}}"`) —
  `JsonReader` strips the quotes when the value is a Boolean/Integer. Unquoted placeholders
  produce invalid JSON.
- **Step definition namespace is global** — all `api_stack/step_definitions/**` share one glue
  path. Reusing an existing regex causes `DuplicateStepDefinition` at startup; namespace
  service steps ("… the sample API …") and reuse `common/CommonSteps.java` for generic ones.
- **`executeApiMethod` auto-retries 5xx up to 5 times, only for idempotent verbs**
  (GET/PUT/DELETE/HEAD/OPTIONS). POST/PATCH are never retried, to avoid double-submits.
  "Called once" assertions on idempotent verbs must still account for the retry.
- **Path params are baked in at registration** — `createDynamicMethod(host, group, params)`
  substitutes `{placeholders}` when it registers, so helpers re-register before each call.
- `@wip` and `@not-automated` are excluded **only by tag expressions**, not by the framework —
  `apiRun` passes `CUCUMBER_TAGS` straight through. The nightly excludes them, and so does the
  reusable PR gate (`run-api-tests.yml`) by default (`exclude_unready: true`). A caller that
  sets `exclude_unready: false` will run them and can be blocked by unfinished tests.
- **Changing tags or step wording can break other repos' PR gates.** Service repos call
  `run-api-tests.yml@main` with their service tag. Renaming or removing a service tag, or
  removing `@wip` from a failing scenario, affects their merges.

## Sensitive — human review required, always
- `src/test/resources/api_stack/data/config.yml` — endpoint URLs and YAML secret fallbacks
- `.github/workflows/` — CI pipelines and secret mappings

## AI pipeline
- `/api-feature <TICKET-KEY(s)> [context]` — `.claude/skills/api-feature/SKILL.md`
- Agents in `.claude/agents/`: `test-planner`, `test-plan-reviewer`, `test-automator`,
  `test-automation-reviewer`.
