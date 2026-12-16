# Test Plan → Automation Guide (for Claude)

> How Claude turns a **finished, house-style test plan** into the automation suite in
> `agentic_api_automation`. This is the bridge between planning and framework code:
>
> - The **test-planner** agent — how the plan was authored (cases, priorities, Automatable
>   verdicts), reviewed by **test-plan-reviewer**.
> - **this file** — how the plan's Automatable=Yes cases become framework code
>   (the **test-automator** agent's playbook, checked by **test-automation-reviewer**).
> - `AUTOMATION_GUIDE.md` — the framework's 7-layer mechanics this relies on. **Authoritative
>   for all "how do I wire it" questions — read it, don't re-derive it here.**
>
> The four agents run in sequence under the `/api-feature` pipeline skill:
> plan → plan review → automate → automation review.
>
> Audience: Claude, in an automation session. The goal is a self-consistent, house-style
> suite for the Automatable=Yes cases, ready for the author → run → fix loop below.

---

## What Claude can and cannot do here

Be honest about this up front, every session — it sets the working loop and avoids false
"it's passing" claims.

**Can:**
- Read the live repo and the plan, then author the full **Automatable=Yes** suite across all
  7 framework layers, matched to house style.
- Wire config, payload templates, `Hooks` registration, helper, namespaced step defs, and
  feature files; reuse the shared generic steps.
- Compile-check the result with `./gradlew testClasses` where the session allows it.

**Cannot (or must not assume it can):**
- **Run `./gradlew apiRun` against the target environment** when the session is sandboxed
  or has no network route to it — it cannot then execute the suite or iterate to green on
  its own.
- Verify field casing, status codes, or timestamp formats against a live response it has
  not actually seen.
- Supply auth secrets or real hostnames, or manufacture fixtures that don't exist yet.

**Therefore the loop is:** Claude authors → **the maintainer runs** `environment=staging
CUCUMBER_TAGS='@sample_users' ./gradlew apiRun` → pastes failures / Allure output → Claude
fixes. A suite is **authored**, never "passing", until a real run proves it. Never claim
otherwise.

**Gaps neither doc closes** (surface these, don't guess):
- Auth secrets + reachable CI/staging hosts (live in env vars / CI secrets, not the plan).
- Wire-level ground truth — exact field names/casing, boolean-vs-int, non-standard timestamp
  formats. Confirm from the OpenAPI contract or a captured response.
- Fixtures for `Partial`/`No` cases (cross-user token, short-TTL token, seed rows, a stub).

---

## Step 0 — Read before writing (the live repo is ground truth)

`AUTOMATION_GUIDE.md` describes the patterns; the **code** is the truth. Before writing a
line, read:

| Read | Why |
| --- | --- |
| The **test plan** (`docs/test-plans/<service>/<service>-test-plan.md`, e.g. `docs/test-plans/sample-users/sample-users-test-plan.md`) | The source of cases, priorities, Automatable verdicts, expected results |
| The plan's **Xray CSV** (`<service>-xray-testcases.csv`) | Case IDs and which rows are manual-only |
| `AUTOMATION_GUIDE.md` | The 7-layer mechanics + non-obvious framework behaviours |
| The **closest canonical suite** | Copy its pattern: `users` (path params, quoted integer placeholders, partial payload shape, schema validation, namespaced steps) |
| `src/test/resources/api_stack/data/config.yml` | Existing hosts/endpoints; you edit **both** `staging:` and `ci:` |
| `src/test/resources/api_stack/data/request_payload.json` | Existing payload templates and token conventions |
| `src/main/java/api_stack/hooks/Hooks.java` | Where endpoints get registered; how existing services do it |
| Existing **generic/shared step defs** | **Reuse** these — redeclaring a step regex throws `DuplicateStepDefinition` at startup |
| Any existing code for the **target service** | Don't duplicate; extend |
| The **OpenAPI** contract (if the service publishes one) | Wire-level truth for fields, codes, headers |

Do this with the file tools; it's not an input to request from the maintainer — it's the
first step Claude takes.

---

## Step 1 — Select what becomes code

Drive selection off the plan's **Automatable** column:

| Verdict | Action |
| --- | --- |
| **Yes** | Automate. Becomes a scenario. |
| **Partial** | Automate **only the assertable slice**; leave the manual slice to Xray. Mark the deferred slice with a `# TODO(<blocker>)` comment or a `@blocked-<reason>` tag so it's visible (the fixture, ticket, or decision from Automation Notes). |
| **No** | **Skip.** These live as manual Tests in Xray (tag `@not-automated` if documented in a feature) — do not invent a way to assert an internal metric/log/queue/event through the API. |

Then tag the features (full convention in Step 4). The gate is **reachability, not priority**:
a suite authored against a not-yet-deployed build is tagged **`@wip`** — *not* the ready
tag — so it stays out of the nightly run until it passes against staging, at which point
`@wip` is dropped and it's promoted to **`@sample_ready`** (and `@regression`). Priority
(`@p1`/`@p2`/`@p3`) is carried in the plan and Xray; a `@p3` one-time case can be dropped
from the suite after its single validated run.

**Clubbed sub-IDs** (`USR-BODY-003a…e`) become a single **Scenario Outline** with one
`Examples` row per sub-ID — keep each sub-ID identifiable in the example so a failure maps
to one row.

**Open expected values** (a code the plan marks `[Open]` / pending Dev): don't hard-code a
guess. Parameterise the expected value in the `Examples` table and tag the scenario
**`@pending_dev_confirm`**, held out of the nightly — confirming Dev's behaviour is then a
one-line Examples edit, never a code change.

**Deferred axes** get their own hold-out tags: **`@parity @dual_run`** (needs a legacy oracle
not in the framework plus an active dual-run window — runs at cutover; assert the parity
*properties* directly without the oracle elsewhere) and **`@pending_impl`** (needs a fixture or
step that doesn't exist yet, e.g. a fixed-id seed record).

---

## Step 2 — Conversion map (plan artifact → framework layer)

Each part of the plan lands in a specific layer. `AUTOMATION_GUIDE.md` is authoritative for
each layer's mechanics; this is the routing.

| Plan artifact | Framework layer | Key rule (see AUTOMATION_GUIDE) |
| --- | --- | --- |
| Endpoint (`METHOD path`, CI/staging hosts) | `config.yml` host + endpoint block; `Hooks.setup()` registration | Add to **both** `staging:` and `ci:`; unique `methodName`; multiple verbs on one path = multiple `apis` entries |
| Request contract / body fields | `request_payload.json` template(s) | **Quote** `{{bool}}`/`{{int}}` placeholders; for optional-**absent** fields use a **separate payload key**, not a blanked value |
| Auth mechanism (from plan §Security / design) | matching helper — static bearer (`SAMPLE_API_TOKEN`) · OAuth2 client-credentials token helper · HMAC signing helper | Secrets via `RequiredEnv`; reuse process-wide token cache; use the credential-hygiene pattern (Step 4) if the exchange carries a cookie/token |
| Positive cases (`USR-POS-`) | happy-path scenarios | one per meaningful branch |
| Body-validation cases (`USR-BODY-`) | negative scenarios / Scenario Outline | separate-payload-key trick for absent fields |
| Method / header cases (`USR-MTH-` / `USR-HDR-`) | parametrised negative scenarios | wrong method needs its own `config.yml` `apis` entry or a raw call — the dynamic registry calls by `methodName` |
| Response-field assertions (`USR-RESP-`) | **reuse generic** field/assertion steps; add service `@Then` only when needed | new step regex must be **namespaced** with the service name |
| Complex / multi-shape payloads | a `*PayloadBuilder` / `*DataGenerator` class beside the helper | e.g. a `PostPayloadBuilder` producing valid / boundary / invalid post bodies |
| Response JSON-schema checks | `src/test/resources/api_stack/schemas/*.schema.json` + `ResponseSpecs` | validate the response shape against a stored schema (e.g. `user.schema.json`) |
| Test-data seeding | drive the service's **own write endpoints** (reuse create steps across glue packages) | session carries the created `id` for the read step; **direct datastore access is a verification fallback only** |
| Negative header / body / auth axes | one raw-`execute(method, auth, accept, contentType, body)` helper varying a single axis | body sentinels `EMPTY`/`BLANK`/`NADA` (see Step 3 note) |

---

## Step 3 — Automating each of the 7 dimensions

| Dimension | How it becomes code | Notes / common Partial |
| --- | --- | --- |
| **Positive** | Happy-path scenario per branch; assert status + mandatory response fields via generic steps | usually all `Yes` |
| **Authorization** | Second token/fixture scoped to a different user/tenant; assert 403 | often `Partial` — needs a cross-user/cross-tenant token fixture |
| **Authentication** | Token-variant helper producing missing / blank / null / malformed / wrong-signature tokens; assert 401 | expired-token variant is often `Partial` (needs a short-TTL / pre-expired fixture) |
| **HTTP methods** | Extra `apis` entries (or a raw call) for the disallowed verbs; assert 405 | the registry invokes by `methodName`, so each verb you test needs to be callable |
| **HTTP headers** | Vary the header map in the helper (missing / wrong `Content-Type` → 415, etc.) | header maps are built in the helper — parametrise there |
| **HTTP body** | Scenario Outline over the sub-ID matrix; required/optional/permutation/invalid/null/blank/zero/empty | absent field → separate payload key; quoted bool/int placeholders |
| **Response fields** | Reuse generic "field present / equals" steps; add JSON-format/schema checks | field-update-persists cases need a follow-up GET (a read-back) |

**Negative-axis pattern & harness limits.** Positive helper methods are typed; the negative
axes (auth / headers / body / method) are driven by a single raw-request helper —
`execute(methodName, rawAuth, rawAccept, rawContentType, rawBody)` — that varies **one** axis
per scenario. Body cases use sentinels: `EMPTY` → `""`, `BLANK` → whitespace, `NADA` → no body
sent; anything else is sent verbatim (malformed JSON, wrong-typed field). The raw helper builds
its spec with `TestContext.requestSetupNoContentType` (a `null` content type sends **no**
`Content-Type` at all) or `requestSetupWithContentType` (sends the exact value, no charset
appended), so both the *missing* and the *wrong* Content-Type cases are automatable. HEAD and
OPTIONS are wired in `ClientHelper` too; each verb you test still needs its own `apis` entry in
`config.yml`, because the registry calls by `methodName`.

Two lighter alternatives to the raw helper: a **session-flag sentinel** baked into the typed
helper for a single required custom header (e.g. a request-id header: session value unset →
auto-UUID, `OMIT` → drop the header, any other value → sent verbatim); and **value-absent via
empty string** (send `param=""` → renders `param=`, which a lenient deserializer drops) when a
template placeholder can't be removed.

---

## Step 4 — Feature-file layout, tagging, and traceability (house convention)

Follow `AUTOMATION_GUIDE.md` for exact paths. Plan-driven suites share a clear shape —
match it.

**One feature file per dimension**, numbered to the methodology, under
`src/test/resources/api_stack/features/<service>/`:

| File | Dimension |
| --- | --- |
| `01_<service>_positive.feature` | Positive |
| `02_<service>_authorization.feature` | Authorization |
| `03_<service>_authentication.feature` | Authentication |
| `04_<service>_http_methods.feature` | HTTP methods |
| `05_<service>_http_headers.feature` | HTTP headers |
| `06_<service>_http_body.feature` | HTTP body |
| `07_<service>_response_fields.feature` | Response fields |

Add extra dimension files where the plan has them (`parity`, `query_params`, …). Skip a
dimension file entirely when the plan marks the whole dimension N/A (e.g. authorization and
authentication for an unauthenticated public API) — record that in the plan, not as empty
features. Each file opens with a **Feature docstring** stating scope, the endpoints and their
auth models, and pointing back to plan sections (`§N`). Don't force a shared `Background`
when endpoints differ in auth — let each scenario state its own `Given`.

**Feature-level tags:** `@<service> @<dimension> @<PROJ-story> @wip`

- `@<service>` + `@<dimension>` (e.g. `@sample_users @http_body`) make the suite selectable
  by service and by dimension.
- `@<PROJ-story>` (e.g. `@PROJ-101`) carries traceability to the ticket at the file level;
  scenario-level case-ID tags (`@USR-POS-001`) tie each scenario to its plan / Xray row.
- **`@wip` until the service is reachable in staging and the scenario passes; then promote
  to `@sample_ready`.** The nightly (`.github/workflows/nightly-tests.yml`) runs
  `(@regression or @sample_ready) and not @wip and not @not-automated`. The `@p1/@p2/@p3`
  tier is optional as a tag — priority lives in the plan and Xray.
- **Hold-out tags** for cases that can't yet join the nightly: `@pending_dev_confirm` (open
  expected value, parameterised in `Examples`) · `@parity @dual_run` (needs a legacy oracle at
  cutover) · `@pending_impl` (needs a missing fixture/step) · `@not-automated` (documented
  manual case).

**In-feature conventions:**
- **Descriptive scenario names**, not TC-ID codes. Tie back to the plan with case-ID tags and
  inline comments referencing plan sections (`# §5.1`).
- **`Scenario Outline` + `Examples`** for every clubbed matrix (enum values, missing-field
  set, id ranges) — one example row per variant, each individually identifiable.
- **Flag assumptions inline** with `# ASSUMPTION:` comments (plus the plan `§`), and pending
  work with `#TODO:` — the automation-side mirror of the plan's Assumptions / Open Questions.

**Steps: what's shared vs per-service.** Cucumber merges glue across every package, so a
scenario can freely mix steps from other services' step-defs — but a duplicate regex fails
the whole suite at startup (`DuplicateStepDefinition`).

- **Genuinely shared, service-agnostic** (defined once — reuse verbatim, don't redeclare):
  - `And I should see the (.*) field to be "(.*)" in the response`
  - `And I should see the (.*) field equal to (-?\d+) in the response`
  - `And the response should contain a non-empty (.*) field`
- **Per-service, namespaced** — the **status-code step is not shared**; each service defines
  its own, phrased with its name: `the sample API response status should be <NNN>`. Same for
  action steps (`I request the users list from the sample API`) and body-shape / domain
  assertions.
- **Token / precondition `Given`s are per-service**, backed by the helper + a process-wide
  cache, e.g. `Given I have a valid sample API token` / `a sample API token for another user`
  / `a sample API token with no write scope` — a distinct token per scope/user is what makes
  the authorization cases automatable.

**Secrets:** every credential via `RequiredEnv` (fails fast) with the blank `config.yml`
`secrets:` block as fallback — never hard-coded, never committed.

**Credential hygiene in helpers.** `context.requestSetup(...)` installs `RequestAssuredFilter`,
which logs request headers and the full response body into Allure/CI. When a call carries or
returns a **secret** (a session cookie, an OAuth `access_token`/`refresh_token`), don't rely on
default logging — either mask the fields (`RequestAssuredFilter.maskSensitive`), suppress body
logging (`TestContext.requestSetupNoBodyLog`, status line + headers only), or build the request
with a **bare `RestAssured.given()` spec** and pass it to `executeApiMethod` (the dynamic method
still resolves host + path, so no URL is hardcoded and nothing sensitive is logged). On failure,
parse defensively: a gateway/WAF can return **non-JSON** (an HTML error page), so never
blind-`jsonPath()` it, and never put a raw body that may echo a token into an assertion message
— surface status + content-type instead.

---

## Worked example — a dimension feature file

Illustrative, against the sample users/posts endpoints (unauthenticated). The plan's positive
rows become `01_sample_users_positive.feature`; the post-body matrix becomes
`06_sample_users_http_body.feature`.

```gherkin
@sample_users @positive @PROJ-101 @wip
Feature: 01 - Sample Users - Positive
  Happy-path coverage for GET /users, GET /users/{id} and POST /posts (no auth).
  Users are listed and fetched by id; a post is created (201) and echoed back.
  Field-persistence is asserted in 07 - Response fields.
  Tagged @wip until the suite passes against staging (plan §2.4); promote to @sample_ready then.

  @USR-POS-001 @p1
  Scenario: The users list is returned
    When I request the users list from the sample API
    Then the sample API response status should be 200
    And the response should contain a non-empty email field

  @USR-POS-002 @p1
  Scenario Outline: Each seeded user can be fetched by id
    When I request user "<id>" from the sample API
    Then the sample API response status should be 200
    And I should see the id field equal to <id> in the response

    Examples:
      | id |
      | 1  |
      | 5  |
      | 10 |

  @USR-POS-003 @p1
  Scenario: A valid post is created
    When I create a post on the sample API with title "hello", body "world" and userId 1
    Then the sample API response status should be 201
    And the response should contain a non-empty id field
```

The body matrix (`USR-BODY-002a…c`, `USR-BODY-003a…c`) collapses to a Scenario Outline. The
expected status is **open** in the plan (the sample API is a fake backend that may accept
invalid bodies), so it is parameterised and held out:

```gherkin
@sample_users @http_body @PROJ-101 @wip
Feature: 06 - Sample Users - HTTP body

  # ASSUMPTION: §6.2 — validation behaviour unconfirmed; expected code parameterised.
  @USR-BODY-002 @USR-BODY-003 @pending_dev_confirm
  Scenario Outline: A missing / blank / null required post field is handled
    When I create a post on the sample API with "<field>" set to "<state>"
    Then the sample API response status should be <expected>

    Examples:
      | field  | state   | expected |
      | title  | missing | 400      |
      | title  | blank   | 400      |
      | title  | null    | 400      |
      | userId | missing | 400      |
      | userId | blank   | 400      |
      | userId | invalid | 400      |
```

The authorization / authentication dimensions are N/A for this public API, and any
**Partial** slices and **No** cases are *not* here — they're the manual rows exported to
`sample-users-xray-testcases.csv`.

---

## Step 5 — The author → run → fix loop

When Claude cannot run the suite itself, after authoring:

1. State clearly what was authored and what's deferred (`Partial` slices, `No` → Xray).
2. Confirm it compiles (`./gradlew testClasses`) if the session allows; otherwise say so.
3. Ask the maintainer to run:
   ```bash
   environment=staging CUCUMBER_TAGS='@sample_users' ./gradlew apiRun
   ```
   (optionally `threads=N`; the task generates the Allure report at
   `target/api-report/index.html`, best-effort if the `allure` CLI is missing).
4. The maintainer pastes failures / Allure output.
5. Claude fixes and returns to step 3.

Account for framework behaviour when writing assertions:
- **`executeApiMethod` auto-retries a 5xx up to 5 times for idempotent verbs only
  (GET/PUT/DELETE/HEAD/OPTIONS); POST/PATCH are never retried.** Idempotency / "called once"
  assertions on idempotent verbs must expect the framework itself to re-fire.
- `TestContext` is thread-local and PicoContainer-injected, and the `api_stack` `@After` hook
  clears it between scenarios — carry state within a scenario with `context.setSession(...)`;
  use `context.getResponseOrFail()` in `@Then`.

Do **not** report the suite as passing/complete based on authoring alone.

---

## Definition of Done (automation)

- [ ] Config added to **both** `staging:` and `ci:` blocks; unique `methodName`s.
- [ ] Payload templates: booleans/integers are **quoted** placeholders; optional-absent
      fields handled with a **separate key**.
- [ ] Endpoints registered in `Hooks.setup()`.
- [ ] Auth via the correct helper pattern; **all secrets via `RequiredEnv`**, YAML fallbacks blank.
- [ ] **No secret leaks in logs** — calls carrying a cookie/token use a bare spec or
      `maskSensitive` / `requestSetupNoBodyLog`; failure paths never log a raw (possibly
      token-bearing) body.
- [ ] Only **Automatable=Yes** cases coded; **Partial** slices coded + deferred slice flagged;
      **No** cases excluded (they're in Xray).
- [ ] Scenarios **traceable to the plan** via case-ID tags (`@USR-POS-001`), inline `§`
      comments and the feature-level `@PROJ-###` tag.
- [ ] Service step regex **namespaced**; generic field/assertion steps **reused**, not
      redefined.
- [ ] Features organised **one file per dimension** (`01_…positive` … `07_…response_fields`),
      tagged `@<service> @<dimension> @<PROJ-###>` + **`@wip`** (promote to `@sample_ready`
      only once the suite passes against staging).
- [ ] Scenario Outlines used for clubbed sub-ID matrices, each example identifiable.
- [ ] **Open expected values parameterised** in `Examples` + tagged `@pending_dev_confirm` —
      not hard-coded guesses; deferred axes carry `@parity @dual_run` / `@pending_impl`.
- [ ] **Seeded via the service's own write paths** (not direct store edits); the
      session carries the ids the read step targets.
- [ ] Idempotency/retry assertions account for the **5xx auto-retry (×5, idempotent verbs only)**.
- [ ] Suite **compiles** (`./gradlew testClasses`); handed to the maintainer to run — not
      claimed as passing.

---

## How Claude should work (operating rules)

- **Read the repo first** (Step 0) — patterns from `AUTOMATION_GUIDE.md`, truth from the code.
- **Hold off on writing files until an explicit go-ahead**, or start on **stable scaffolding**
  (auth helper, shared steps, fixtures) that won't churn if the plan PR / build isn't final.
- **Work in a branch** named `PROJ-###-short-kebab-description` (e.g.
  `PROJ-102-sample-users-automation`); commit or push only when asked.
- **Create new files whole; edit existing ones surgically** — read the file first, make the
  smallest exact-match replacement, and review the diff before moving on. Deletions are
  explicit (`git rm`), never a side effect.
- **Search content, not just filenames** — grep for step regexes before adding one.
- **Re-read file state before editing** — the maintainer may change files between turns.
- **Treat `config.yml` and `.github/workflows/` as sensitive** — changes there always get
  human review.
- **Never fabricate** env values, hostnames, field names, or status codes — read them or flag
  them as unknown.
- **Never claim a run passed** that Claude didn't execute.

---

## Quick reference

| Thing | Value |
| --- | --- |
| Run command | `environment=staging CUCUMBER_TAGS='@sample_users' ./gradlew apiRun` |
| Compile only | `./gradlew testClasses` |
| Env select | `environment` = `staging` \| `ci` |
| Report | `target/api-report/index.html` (best-effort, needs `allure` CLI) |
| Nightly | `.github/workflows/nightly-tests.yml` — `(@regression or @sample_ready) and not @wip and not @not-automated`; dispatch inputs `environment`, `cucumber_tags` |
| Tag scheme | `@<service>` · `@<dimension>` · `@PROJ-###` · case IDs `@USR-POS-001` · `@p1`–`@p3` · `@wip` → `@sample_ready` · hold-outs `@pending_dev_confirm` / `@parity @dual_run` / `@pending_impl` / `@not-automated` |
| Feature layout | one file per dimension: `01_…positive` … `07_…response_fields` |
| Automate | `Yes` = code · `Partial` = code the assertable slice + flag rest · `No` = skip (Xray) |
| Traceability | case-ID tags + inline `§` comments + feature `@PROJ-###` tag |
| Negative axes | raw-`execute(method,auth,accept,contentType,body)`; body sentinels `EMPTY`/`BLANK`/`NADA`; missing / wrong `Content-Type` via `requestSetupNoContentType` / `requestSetupWithContentType`; each tested verb needs an `apis` entry |
| Seeding | drive the service's own write paths (reuse cross-package steps); direct datastore = verification fallback |
| Framework gotcha | 5xx auto-retry ×5 (idempotent verbs only); global glue namespace (namespace new steps) |
| Layers | config.yml · request_payload.json · Hooks · Helper · step defs · features · runner |
| Plan artifacts | `docs/test-plans/sample-users/sample-users-test-plan.md` · `sample-users-xray-testcases.csv` |
| Pipeline | `/api-feature`: test-planner → test-plan-reviewer → test-automator → test-automation-reviewer |
| Can't do (sandboxed) | run the suite / reach endpoints / verify wire format — author → maintainer runs → fix |
| Sister guide | `AUTOMATION_GUIDE.md` (framework mechanics) |

---
