# agentic_api_automation

A plan-driven API test automation framework (Java 17 · Cucumber 7 · REST Assured 5 · TestNG ·
Allure) with an AI-assisted delivery pipeline built on Claude Code agents and skills.

It ships with one sample service, **users**, tested against the public
[JSONPlaceholder](https://jsonplaceholder.typicode.com) API, so it runs anywhere with no secrets.

## What's inside

| Area | Where | What it shows |
| --- | --- | --- |
| Framework | `src/main/java/{client,utils,deserializers,hooks}` | Config-driven dynamic API client, thread-local test context, JSON payload templating, secret masking in logs/reports, safe 5xx retry |
| Sample service | `src/main/java/api_stack/{helpers,step_definitions}/users` | Helper / step-definition split, raw negative-axis helper, shared generic steps |
| Features | `src/test/resources/api_stack/features/users` | One feature file per test dimension, case-ID tags tracing to the plan |
| Test plan | `docs/test-plans/sample-users/` | House-style plan with priorities, Automatable verdicts, traceability, open questions + Xray CSV |
| Guides | `TEST_PLAN_GUIDE.md`, `TEST_PLAN_AUTOMATION_GUIDE.md`, `AUTOMATION_GUIDE.md` | How to write a plan, how a plan becomes code, framework mechanics |
| AI pipeline | `.claude/skills/api-feature`, `.claude/agents/` | Orchestrated plan → review → automate → verify → review → promote → draft PR |
| CI | `.github/workflows/nightly-tests.yml` | Nightly tag selection + on-demand runs per environment |
| PR gate | `.github/workflows/run-api-tests.yml`, `docs/ci/service-repo-pr-gate.yml` | Reusable workflow service repos call on their PRs to block merges on failing API tests |

## Quick start

```bash
# JDK 17 recommended for launching Gradle 8.4
export JAVA_HOME=$(/usr/libexec/java_home -v 17)   # macOS

environment=staging CUCUMBER_TAGS='@sample_users' ./gradlew apiRun
open target/api-report/index.html   # needs the allure CLI; raw results are in target/results
```

Run exactly what the nightly runs:

```bash
environment=staging CUCUMBER_TAGS='(@regression or @sample_ready) and not @wip and not @not-automated' ./gradlew apiRun
```

## How a request flows

```
feature step ─▶ UsersSteps ─▶ UsersHelper ─▶ ClientHelper ─▶ REST Assured ─▶ API
                    │              │              │
                    │              │              └─ host + URL + verb from config.yml,
                    │              │                 5xx retry for idempotent verbs only
                    │              └─ payload from request_payload.json ({{placeholders}}),
                    │                 headers, records response in TestContext
                    └─ assertions (status, schema, fields) via TestContext.getResponseOrFail()
```

`RequestAssuredFilter` logs every request/response into the Allure report with
`Authorization`/API-key headers and token fields masked.

## Tag lifecycle

| Tag | Meaning |
| --- | --- |
| `@sample_users` | service tag |
| `@positive`, `@http_headers`, `@http_body`, `@response_fields` | dimension tags |
| `@USR-POS-001` … | case ID, traces to the plan and Xray |
| `@wip` | new or blocked — not in the nightly |
| `@pending_dev_confirm` | expected value is an open question — never bend the assertion |
| `@not-automated` | documented manual case (lives in the Xray CSV) |
| `@sample_ready` / `@regression` | promoted — selected by the nightly |

The sample deliberately keeps 11 `@wip @pending_dev_confirm` scenarios. The contract expects
4xx for invalid input, but the fake backend accepts it. They show that the framework records
a mismatch as an open question rather than loosening the assertion.

## The AI pipeline (`/api-feature`)

```
/api-feature PROJ-101 users docs/contracts/users-openapi.yaml
```

1. **test-planner** drafts the plan + Xray CSV from the tickets and contract (`TEST_PLAN_GUIDE.md`).
2. **test-plan-reviewer** (independent, read-only) builds its own requirement inventory and
   reports coverage gaps; the planner incorporates findings (max two rounds).
3. **test-automator** turns `Automatable = Yes` cases into code (`TEST_PLAN_AUTOMATION_GUIDE.md`),
   runs them locally, and fixes test-side failures only.
4. Branch is pushed and the nightly workflow is dispatched on it for each environment.
5. **test-automation-reviewer** (independent, read-only) checks plan ↔ code traceability,
   landmines and the actual results.
6. Only scenarios seen passing locally **and** in CI are promoted from `@wip` to the ready tag.
7. A **draft PR** is opened with the plan, coverage, per-scenario results and open questions.
   A human validates and merges.

## Gating a service's PRs on these tests

`run-api-tests.yml` is a reusable workflow. A service repo adds a small caller workflow and
makes it a required status check, so a PR can't merge while its API tests fail.

1. Copy `docs/ci/service-repo-pr-gate.yml` into the service repo as
   `.github/workflows/api-test-gate.yml`. Set `service_tags` to the service's tag and replace `<owner>`.
2. If this test repo is **private**, create a GitHub App with *Contents: read*, install it on
   this repo, and pass `app_id` plus the `TEST_REPO_APP_PRIVATE_KEY` secret. A public repo
   needs nothing extra.
3. In the service repo, go to **Settings → Branches → main → Require status checks** and add
   `api-tests / API tests (@<service>)`.

| Input | Default | Purpose |
| --- | --- | --- |
| `service_tags` | required | Tag expression for the service, e.g. `@sample_users` |
| `environment` | `ci` | `ci` or `staging` |
| `exclude_unready` | `true` | Adds `and not @wip and not @not-automated`, so unfinished tests never block a PR |
| `threads` | `1` | Parallel scenarios |
| `test_repo` / `test_ref` | `<caller owner>/agentic_api_automation` / `main` | Which test code runs; pin a tag or SHA for reproducible gates |
| `app_id` | blank | GitHub App for checking out a private test repo |

Each run uploads the HTML report and raw Allure results as artifacts. It also writes a summary
with pass/fail counts and the names of any failed scenarios, and exposes `outputs.result`
(`success` / `failure`) for later jobs, e.g. a PR comment. `pr-self-test.yml` runs this
repo's own PRs through the same gate.

## Adding a service

See `AUTOMATION_GUIDE.md`. In short: add the host and endpoints to **both** `staging:` and
`ci:` in `config.yml`, add payload templates, write `<Service>Helper` and `<Service>Steps`
(namespaced regexes), add numbered dimension feature files tagged `@wip`, run, then promote.
