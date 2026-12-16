# agentic_api_automation — Test Plan Authoring Guide

> How to design and write an API **test plan** for any service covered by this repo, in the
> house style, optionally publish it to your team wiki, and export the manual cases to Xray.
> This is the design-stage companion to `AUTOMATION_GUIDE.md` (which covers turning an
> approved plan into framework code).
>
> **Two audiences:** the QE author and Claude, when co-authoring a plan in a future session
> (directly, or through the `/api-feature` pipeline). Both should follow the same method,
> skeleton, and quality bar so every plan reads the same and nothing gets dropped.
>
> Canonical example in the repo: `docs/test-plans/sample-users/sample-users-test-plan.md`
> (by-endpoint, dimension-aligned, with an Automation Coverage section) and its Xray CSV
> `sample-users-xray-testcases.csv` beside it. The sample service is **users**, exercised
> against the public JSONPlaceholder API (`https://jsonplaceholder.typicode.com`). Copy the
> closest shape — see §"Plan structure" below.

---

## Golden rules (non-negotiable)

1. **Read the source first — never infer.** Every expected result must trace to something
   read directly: the design doc (e.g. `DESIGN-1`), the dev story, the OpenAPI contract
   (e.g. `docs/contracts/users-openapi.yaml`), or a sibling plan. Do not cite a doc you have
   not actually opened.
2. **One methodology, applied per endpoint** — the 7 dimensions below, every time.
3. **Club similar variants, but keep atomic sub-IDs.** A clubbed row must still tell you
   *which* variant failed (`USR-BODY-003a…e`), or execution can't localise the break.
4. **Surface assumptions.** List them in their own section. Never bury a load-bearing
   assumption inside an expected-result cell where a reader can't see it's provisional.
5. **Parity migrations need a traceability matrix and golden files.** For any "behave
   exactly like the legacy system" migration, map each case to the requirement it proves,
   and snapshot the legacy responses *before* cutover — the oracle disappears after.
6. **Every plan lands in the repo** as `.md`, and — if your team publishes to a wiki — in
   the wiki too, kept in sync.
7. **Every case carries an Automatable verdict** (Yes / No / Partial). The **No** and
   **Partial** cases must exist as manual Tests in Xray — export them via the Xray CSV
   (see §"Exporting cases to Xray"). Automatable (Yes) cases become framework code.

---

## Step 0 — Gather the source material

Before writing a single case, collect and read these. Note what's missing — gaps become
Assumptions or Open Questions, not silent guesses.

| Source | Where | What you get |
| --- | --- | --- |
| QE task / epic | Issue tracker (e.g. `PROJ-101`) | Scope boundary, story range, estimation target |
| Dev stories | Issue tracker, linked from the epic (e.g. `PROJ-102`) | Exact endpoint list, field names, error codes |
| Governing design | Design doc (e.g. `DESIGN-1`) | Behaviour, branching, decisions, what's out of scope |
| API contract | OpenAPI/Swagger (e.g. `docs/contracts/users-openapi.yaml`) | Request/response schema, status codes, headers |
| Sibling / prior plans | `docs/test-plans/<service>/`, team wiki | House style to match, cases to reuse |
| Impl design notes | Service repo `docs/` | Auth mechanism, stubs, feature flags, dead-letter behaviour |
| The live API itself | `curl` / a throwaway REST Assured call | The **actual** wire format — which may differ from the doc |

Auth rule of thumb worth confirming per service: **service-to-service internal hops usually
use machine credentials (client-credentials / workload identity); external-facing boundaries
usually use end-user tokens issued through the API gateway.** Confirm against the actual
design — don't assume from the story title.

For the sample service: the real JSONPlaceholder API is **unauthenticated**. Wherever this
guide shows auth cases, they describe a hypothetical bearer token read from the
`SAMPLE_API_TOKEN` env var — the shape a real service would have.

---

## The methodology — the 7 dimensions

Apply this sequence to **every endpoint**. This is the QE standard; it maps onto the plan
sections in the next table.

| # | Dimension | Cases to cover |
| --- | --- | --- |
| 1 | **Positive** | The happy path(s) — one per meaningful branch (e.g. user with posts vs user with none). Your first test. |
| 2 | **Authorization** | Does the caller have permission? In-scope vs cross-user/cross-tenant; tenant isolation (e.g. a token issued for org A must not act on an org B resource). |
| 3 | **Authentication** | Valid token · invalid token · blank/empty · null · malformed · expired · wrong signature/scheme. |
| 4 | **HTTP methods** | Valid method → works; every other method on the path → `405` (or the contract's documented code). |
| 5 | **HTTP headers** | Valid headers → works; invalid · blank/empty · null · zero · wrong `Content-Type` (`415`) · missing `Accept`. |
| 6 | **HTTP body** | Required fields · optional fields · permutation & combination of fields · each field passed invalid / null / blank / zero / empty / wrong-type / oversized. |
| 7 | **Response fields** | Every mandatory field present & non-empty · optional fields · expected status code · error-message shape · valid JSON format · expected field **updates persist** (read-back). |

**Where each dimension lands in the plan:**

| Dimension | Plan section |
| --- | --- |
| Positive | §4 Functional — happy-path branches (`FT-`) |
| Authorization | §8 Security — Auth & Authz |
| Authentication | §8 Security — Auth & Authz + §4 auth-failure cases |
| HTTP methods | §4 Functional — method table (`FT-`) |
| HTTP headers | §4 Functional / §3 Schema |
| HTTP body | §3 Schema (`SC-`) + §4 Functional validation (`FT-`) |
| Response fields | §3 Schema response contract (`SC-`) + §4 expected-response cells |

---

## Case-design conventions

- **ID prefixes.** Three conventions are supported — match the plan you're extending:
  - *By test-type*: `SC-` schema · `FT-` functional · `IT-` integration · `CT-` config.
  - *By endpoint/area, split positive/negative*: `<AREA>-F##` functional-positive ·
    `<AREA>-N##` negative · `<AREA>-I##` integration · `<AREA>-C##` config — e.g. `USR-F01`,
    `PST-N03`, `CFG-01`. The area prefix is the endpoint/feature (`USR` users, `PST` posts).
  - *By service + dimension* (the sample plan's style): `<SVC>-<DIM>-###`, with dimension
    codes `POS` `AUTHZ` `AUTHN` `MTHD` `HDR` `BODY` `RESP` for the 7 axes — e.g.
    `USR-POS-001`, `USR-AUTHN-002`, `USR-BODY-003` — plus behaviour codes for net-new areas
    (`DRV` derivation, `EVT` event-log, `CON` consistency, `BF` backfill, `PAR` parity).
  Security and Regression cases live in labelled table rows. Use the **same IDs the automation
  scenarios reference** as case-ID tags (`@USR-POS-001`) — see `TEST_PLAN_AUTOMATION_GUIDE.md`.
- **Atomic sub-IDs for clubbed rows.** Parametrised variants share one row but carry
  explicit sub-IDs: `USR-BODY-003a` (null), `USR-BODY-003b` (blank), `USR-BODY-003c` (wrong
  type)…
- **Priority legend** (put it right under the metadata header):
  **P1** = positive / happy-path cases — tested mandatorily before every ship · **P2** =
  negative cases — verifying rejection and error messages · **P3** = one-time cases —
  validated once and not re-run in regression.
- **Automation tags** (on the feature files, once automated): service tag `@sample_users`,
  the case-ID tag (`@USR-POS-001`), optional ticket tag (`@PROJ-101`), plus **`@wip`** until
  the service is reachable in staging, then **`@regression`** — and the nightly **ready tag
  `@sample_ready`** once the suite is stable. The `@p1/@p2/@p3` tier is optional. A case with
  an **open expected value** is parameterised in the Cucumber Examples table and tagged
  `@pending_dev_confirm` (held out of `@regression` until Dev confirms — a one-line Examples
  edit, not a code change). Cases kept as feature-file documentation but never run carry
  `@not-automated`. Full scheme in `TEST_PLAN_AUTOMATION_GUIDE.md`.
- **Automatable column** (Yes / No / Partial) on every case table, with a paired
  **Automation Notes** column giving the reason for any **No** or **Partial**:
  - **Yes** — fully exercisable by the framework via the public API. Becomes automation.
  - **No** — cannot be asserted through the API (internal metric/log/dead-letter side
    effect, a device-level E2E flow, an ArchUnit/code-structure check, an unexposed field).
    Lives as a **manual** Test in Xray.
  - **Partial** — the API can assert part of it, but a slice needs a fixture that doesn't
    exist yet, a manual observation, or a pending contract decision (e.g. "needs a
    cross-tenant token fixture", "expected code unconfirmed"). The automatable slice
    becomes code; the manual slice goes to Xray.
  - Put the reason in **Automation Notes**, not in the Automatable cell — keep the verdict
    a clean `Yes/No/Partial` so it's filterable.
- **Recommended case-table columns** (design time):
  `| # | Pri | Scenario | Expected | Automatable | Automation Notes |`.
  When the table doubles as a run sheet, append `| Test Results | Bug | Comments |`.
- **Estimation convention:** 1 story point = 1 working day. Fill the QE Estimation table
  (plan + execution, staging + prod). If your tracker's API doesn't return story points
  reliably, verify them in the tracker UI rather than trusting a blank.
- **Every expected result must be assertable** — if it isn't via the API, that's exactly
  what makes the case `No`/`Partial`; record it and route it to Xray rather than writing a
  case that can't pass or fail.

---

## Deciding — priority & automatable heuristics

Two verdicts get assigned to every case — **priority** and **automatable**. Assign them
with these rules so they stay consistent across plans and across authors.

### Priority (P1 / P2 / P3)

Priority here is about **test cadence** — how often a case is run — not risk.

| Verdict | Meaning | Typical cases |
| --- | --- | --- |
| **P1** | **Positive / happy-path** cases. Tested **mandatorily before every ship** — the core regression suite. | Valid request per branch · required fields present and accepted · valid auth · mandatory response fields present · successful field update persists |
| **P2** | **Negative** cases — verifying **rejection and the error message / shape**. Run as the negative suite. | Missing / invalid / null / blank body fields → 4xx · invalid / expired / missing token → 401 · cross-user / cross-tenant → 403 · wrong method → 405 · wrong `Content-Type` → 415 · error-body shape |
| **P3** | **One-time** cases — validated **once and not re-run** in regression (structural facts that don't change). | Unknown-extra-field tolerance · `Accept`-header edge cases · JSON-format / schema-shape checks · audit-log / side-effect spot checks |

Practical consequence: P1/P2 belong in the recurring run; a P3 case is validated once then
retired. But the *gate* for `@regression` is **reachability** — an automated suite stays `@wip`
until it passes against staging (see `TEST_PLAN_AUTOMATION_GUIDE.md`), whatever the tier.

### Automatable (Yes / No / Partial)

Ask: *can REST Assured see the effect — in the response, or in a follow-up API read?*

| Verdict | Assign when | Route |
| --- | --- | --- |
| **Yes** | The whole assertion is on the API surface (status code, response field, or a read-back via a GET), and the fixtures exist or are cheap to build. | Framework code |
| **No** | The thing to verify is **not** on the API surface — an internal metric, a log line, a dead-letter message, a message-bus event you can't consume from the API-automation layer, a device-level E2E flow, an ArchUnit/code-structure check, timing/ordering internals, or an unexposed field. | Manual Test in Xray |
| **Partial** | The API asserts part, but a slice is blocked by a missing fixture/stub/seed, a pending contract/decision (expected code unknown), or a manual observation needed alongside the API check. | Code the assertable slice; send the manual/blocked slice to Xray |

The tie-breaker: if the effect only shows in **logs / metrics / dead-letter queues / events /
another system**, it's **No**. If it's half-in-half-out, it's **Partial** — and the Automation
Notes column must say *which* half and *what unblocks it* (the fixture, the ticket, the
decision). A `Partial` with no note is just an undecided `No`.

### Category (for the Xray CSV)

Assign one per manual case, for the CSV's `Category` column:

| Category | Use for |
| --- | --- |
| Functional | Positive paths, accepted-input behaviour |
| Negative | Validation failures, rejected input, error paths |
| Security | Auth, authz, tenant isolation, credential handling |
| Non-Functional | Metrics, logging, observability, performance-adjacent checks |
| E2E | Device-level or cross-system end-to-end flows |
| Regression | "Existing flow still works" checks |

---

## The plan skeleton (canonical, single-endpoint) — copy-paste

This mirrors `sample-users-test-plan.md`. Fill every `<…>`; delete sections that truly
don't apply and renumber.

```markdown
# [Backend] <Service / Feature> — Test Plan (<TICKET-IDS>)

> Source: Draft — to be published to the team wiki (optional)
> Governing design: <DESIGN-N — title + link>

| Manager | Developer(s) | QE Engineer(s) | Test Plan Creator(s) | Creation Date |
| --- | --- | --- | --- | --- |
| <manager> | <dev(s)> | <QE engineer> | <plan author> | <YYYY-MM-DD> |

**Priority legend:** **P1** = positive / happy-path, tested every ship · **P2** = negative, error-message verification · **P3** = one-time, validated once and not re-run.
**Automatable:** Yes = framework code · No = manual Test in Xray · Partial = automatable slice coded, manual slice in Xray.

## 1.0 Overview
<What the service does, the one-paragraph QE bar (what "correct" means), and the primary endpoint(s).>

## 2.0 Scope and Direction
### 2.1 Product Requirements and Related Docs
| Type | Document |
| --- | --- |
| Governing Design | <link> |
| API definition (OpenAPI) | <link, e.g. docs/contracts/users-openapi.yaml> |
| Dev story / spike | <link> |
| QE task | <link> |
| API Endpoints | **CI:** <host> **Staging:** <host> **Prod:** <host> |

### 2.2 QE Estimation
| Component | Estimation |
| --- | --- |
| Test Plan — Staging |  |
| Test Execution — Staging |  |
| Test Plan — Prod |  |
| Test Execution — Prod |  |

### 2.3 Scope of Testing
**2.3.1 What is Tested** — <bullets>
**2.3.2 What is Not Tested** — <bullets, each with the ticket/reason it's out of scope>

### 2.4 Test Dependencies
<Mocks/stubs, feature flags, test-data pools, env hostnames, seed fixtures.>

### 2.5 Test Approach
<Schema / Functional / Integration / Regression — one line each on how you'll exercise them.>

## 3.0 API Schema Testing        <!-- dimensions: Body (contract), Response fields -->
### Endpoint: `<METHOD> <path>`
Request Contract: ```<json>```   Response Contract: ```<json>```
| # | Pri | Schema Check | Expected | Automatable | Automation Notes |
| SC-01 | P1 | … | … | Yes |  |

## 4.0 API Functional Testing     <!-- dimensions: Positive, Methods, Headers, Body validation -->
### 4.1 Happy Path — <branches>
| # | Pri | Scenario | Expected | Automatable | Automation Notes |
| FT-01 | P1 | … | … | Yes |  |
### 4.2 <Failure family, e.g. Auth/upstream>
### 4.3 Request Validation — 4xx  (atomic sub-IDs)

## 5.0 API Integration Testing     <!-- multi-hop chains, idempotency, concurrency -->
| # | Pri | Test Summary | Expected | Automatable | Automation Notes |
| IT-01 | P1 | … | … | Partial | needs downstream stub |

## 6.0 Configuration Testing        <!-- feature flags, per-env config, secrets routing -->

## 7.0 Simple Performance Testing    <!-- link to the NFR plan / ticket -->

## 8.0 Security Testing              <!-- dimensions: Authorization, Authentication -->
### 8.1 Authentication & Authorization

## 9.0 Regression Testing            <!-- existing flows unaffected -->

## 10.0 Business Requirements Validation / Open Questions
| Question / Requirement | Owner | Status | Comments |
<!-- Status = OPEN / TO CONFIRM / RESOLVED; split a long resolved set into its own table -->

## 11.0 Automation Coverage
<!-- One row per feature file -> dimension; note reused helpers/steps + new code. All @wip until
     the service is reachable in staging, then @regression. Mark manual rows [Manual] in §3-§9. -->
| Feature file | Dimension | Notes |
| `01_<service>_positive.feature` | Positive | … |
```

---

## Plan structure — pick the shape that fits

Three structures are supported. Pick by endpoint count and similarity:

| Shape | When | Example | §3+ organised by |
| --- | --- | --- | --- |
| **By test-type** | One or a few endpoints | A single `GET /users/{id}` lookup plan | §3 Schema · §4 Functional · §5 Integration · §6 Config |
| **By endpoint** | A handful of *distinct* endpoints, each with its own contract/auth | `sample-users` (users reads + posts CRUD) | one §N per endpoint — Schema + Functional Positive + Functional Negative — then shared §Integration / §Security / §Config / §Open Questions |
| **Shared-dimensions-once** | Many endpoints behind one uniform contract | A ~10–17-endpoint admin surface behind one gateway token | common dimensions once, then per-endpoint Positive/Body/Response |

The 7-dimension methodology runs *inside* whichever shape you pick, and plans state it inline
("Positive → Authorization → … → Response fields"). The **by-endpoint** shape lines up most
directly with the automation's one-feature-file-per-dimension layout.

Not every plan has to enumerate cases inline: a plan may point to an **Xray Test Set** with
story links instead of markdown case tables, or group by **contract semantics** (Read / Write /
Conditional / Scope) rather than the 7 dimensions. The 7-dimension methodology is the house
standard for new plans — match the surrounding plans when extending an existing area.

### Shared-dimensions-once (detail)

When a plan covers **many endpoints that share the same auth, method, and header
behaviour** (e.g. an admin surface of ~10–17 endpoints all behind the same gateway-issued
bearer-token contract), do **not** repeat dimensions 2–5 per endpoint. Instead:

- Specify the **shared dimensions once** in a `§4.1 Common Contract` block (auth, methods,
  headers, and any uniform subscription/error behaviour).
- Then per endpoint, walk only the **endpoint-specific** dimensions: **Positive → HTTP
  body → Response fields**.

This keeps it DRY without dropping a dimension. State the reduction explicitly in the
Overview ("those dimensions are specified once in §4.1 and applied to every endpoint").
Reserve full per-endpoint expansion for endpoints that genuinely differ.

---

## Quality bar — Definition of Done checklist

These are the improvements plans repeatedly need to move from "catalogue" to
"execution-ready". Tick them off before publishing.

- [ ] **Execution-ready tables** — each case table has a `Result` column (default `NOT RUN`)
      and a `Bug` column (Comments optional) so it doubles as the run sheet.
- [ ] **Automatable verdict on every case** (Yes/No/Partial), with a reason in Automation
      Notes for every No and Partial.
- [ ] **Xray CSV exported** for all **No + Partial** cases, imported, and the created Tests
      linked to the epic (see §"Exporting cases to Xray").
- [ ] **Automation Coverage section** present — feature-file → dimension map, reused helpers
      noted, `@wip`-until-staging status.
- [ ] **Manual rows marked `[Manual]`** in the case tables (the row-level mirror of
      `Automatable = No`).
- [ ] **Atomic sub-IDs** on every clubbed/parametrised row.
- [ ] **Assumptions section** — load-bearing assumptions surfaced, not buried in
      expected-results. Flag any unverified one (e.g. "client endpoint list — unverified").
- [ ] **Entry / Exit criteria** — when testing can start (env deployed, stub reachable,
      seed data present) and what "done" means (all P1 pass, parity holds across the set).
- [ ] **Traceability matrix** — scope area → tickets → case-ID ranges → (for parity) legacy
      baseline. Especially important for parity migrations.
- [ ] **Test-data recipes** — how to manufacture each precondition, seeding through the
      service's **own write/ingest endpoints** (not by editing the store directly — direct DB
      is a verification fallback), not just "valid test data".
- [ ] **Golden-file snapshots** for any parity oracle with a shelf life (capture the legacy
      responses before the legacy system is decommissioned).
- [ ] **Coverage summary** — case counts per section + an error-code coverage checklist
      mapping every code in the contract's registry to a case.
- [ ] **Risk register** — what could invalidate sections, and the mitigation.
- [ ] **Wiki URL backfilled** into the `.md` blockquote after publishing (if published).

### Traceability matrix template

```markdown
| Requirement / design ref | Ticket | Case IDs | (Parity) baseline |
| --- | --- | --- | --- |
| <requirement> | <PROJ-NNN> | SC-01, FT-03…07 | <legacy snapshot ref> |
```

### Entry / Exit criteria template

```markdown
**Entry:** <service> deployed to staging · <stub/mock> reachable · seed data present · contract frozen.
**Exit:** all P1 cases pass · no open P1 defects · parity holds across the <N>-item data set · plan PR merged.
```

---

## Common mistakes / anti-patterns

The recurring failure modes in API test plans, with the fix. Most map to a Golden Rule or a
DoD item; they're collected here so they're easy to scan before a review.

| Anti-pattern | Why it hurts | Fix |
| --- | --- | --- |
| **Assumptions baked into expected-results** | A load-bearing assumption hidden in a cell reads as fact; a reviewer can't see it's provisional, so nobody challenges it. | Pull it into a dedicated Assumptions section; flag unverified ones explicitly. |
| **Unverified assumption used to cut scope** | e.g. excluding endpoints because "the client app doesn't call them" — never confirmed against the real client. Whole sections rest on a guess. | Label the assumption unverified and **gate automation on confirming it** before building. |
| **Clubbing that loses granularity** | One row for five variants with a single ID — when it fails you can't tell which variant broke. | Keep the clubbed row but give atomic sub-IDs (`USR-BODY-003a…e`). |
| **Asserting what the API can't see** | A case whose expected result isn't observable via the API (an internal tier, a mapping) can neither pass nor fail. | Mark it `No`/`Partial` and route to Xray, or move it to "What is Not Tested". |
| **Trusting the spec's format over the wire** | Labelling a field "ISO-8601" when the legacy format is separator-less and non-standard makes the assertion check the wrong thing. Likewise, assuming a fake/mock API persists writes when it doesn't. | Verify the **actual** format and behaviour from a real response, not the doc's claim. |
| **No traceability on a parity migration** | Can't prove nothing in the contract was dropped. | Add the case ↔ requirement ↔ story matrix. |
| **Ignoring the parity-oracle shelf life** | Parity cases diff against a live legacy system that disappears at cutover — after which there's nothing to compare to. | Snapshot legacy responses to **golden files before** decommission. |
| **No entry/exit criteria** | Nobody knows when testing can start or what "done" means; plans stall or ship half-run. | State entry (env/stub/seed ready) and exit (all P1 pass, parity holds) gates. |
| **Thin test-data recipes** | "Valid test data" with no recipe for a specific precondition (a user with zero posts, a post owned by another user) blocks execution. | Write the concrete recipe for each non-trivial precondition. |
| **Referencing a doc you didn't read** | Citing a design doc/contract from memory produces wrong expected results. | Read the source directly first — always. |
| **NFR crammed into the functional plan** | Load/NFR detail bloats the functional plan and gets reviewed against the wrong bar. | Split it into a `<service>-nfr-test-plan.md` companion. |
| **Deferred dimensions silently dropped** | "We'll do the body-permutation matrix later" — and it's forgotten. | Track deferred dimensions as an explicit open item, not an omission. |
| **Empty QE Estimation table** | Left blank, so the plan carries no commitment. | Fill it — 1 SP = 1 working day. |

---

## Worked example — one endpoint through all 7 dimensions

*Sample endpoint: `POST /posts` on the users service (JSONPlaceholder) — creates a post owned
by a user. The real API is unauthenticated; the auth rows assume a hypothetical bearer token
supplied via `SAMPLE_API_TOKEN`, as a production service would require.*

Request contract:
```json
{ "userId": "integer (required, must reference an existing user)",
  "title":  "string (required)",
  "body":   "string (optional)" }
```
Response contract:
```json
{ "id":     "integer (always)",
  "userId": "integer (always, echoes request)",
  "title":  "string (always, echoes request)",
  "body":   "string (when supplied)" }
```

> Wire-vs-doc note (see anti-patterns): JSONPlaceholder **fakes** writes — `POST /posts`
> returns `201` with `id: 101` but nothing persists, and it is lenient on validation and
> methods. Expected results below describe the **contract** a real service would honour;
> where the sample API diverges, the case is `Partial` or `@pending_dev_confirm` and the
> Automation Notes say so.

**1 — Positive**

| # | Pri | Scenario | Expected | Automatable | Automation Notes |
| --- | --- | --- | --- | --- | --- |
| USR-POS-001 | P1 | Valid post, all required fields (`userId=1`, `title`) | 201; `id` non-null integer; `userId`/`title` echoed | Yes |  |
| USR-POS-002 | P1 | Valid post with optional `body` | 201; `body` echoed | Yes |  |

**2 — Authorization**

| # | Pri | Scenario | Expected | Automatable | Automation Notes |
| --- | --- | --- | --- | --- | --- |
| USR-AUTHZ-001 | P1 | Token scoped to user 1 creates a post for user 1 | 201 | Yes |  |
| USR-AUTHZ-002 | P2 | Token scoped to user 1 creates a post with `userId=2` | 403; no post created | Partial | Sample API has no auth — assertion is `@pending_dev_confirm` until a token-enforcing environment exists |
| USR-AUTHZ-003 | P2 | Cross-tenant token (org A token on an org B user) | 403 | Partial | Needs tokens for two tenants mintable in staging; assert once the cross-tenant fixture exists |

**3 — Authentication**

| # | Pri | Scenario | Expected | Automatable | Automation Notes |
| --- | --- | --- | --- | --- | --- |
| USR-AUTHN-001 | P1 | Valid bearer token from `SAMPLE_API_TOKEN` | 201 | Yes |  |
| USR-AUTHN-002a…e | P2 | Missing · blank · null · malformed · wrong-signature token | 401 each; no post created | Yes |  |
| USR-AUTHN-003 | P2 | Expired token | 401 | Partial | Needs a short-TTL / pre-expired token fixture |

**4 — HTTP methods**

| # | Pri | Scenario | Expected | Automatable | Automation Notes |
| --- | --- | --- | --- | --- | --- |
| USR-MTHD-001 | P1 | `POST /posts` (valid) | 201 | Yes |  |
| USR-MTHD-002a…c | P2 | `PUT · PATCH · DELETE` on the `/posts` collection | 405 each | Yes | Sample API returns 404 for these — expected code held in Examples, `@pending_dev_confirm` |

**5 — HTTP headers**

| # | Pri | Scenario | Expected | Automatable | Automation Notes |
| --- | --- | --- | --- | --- | --- |
| USR-HDR-001 | P1 | `Content-Type: application/json; charset=UTF-8` (valid) | 201 | Yes |  |
| USR-HDR-002 | P2 | Missing / wrong `Content-Type` (e.g. `text/plain`) | 415 | Yes |  |
| USR-HDR-003a…c | P3 | `Accept` missing · blank · unsupported | 200-family with JSON, or 406 per contract | Yes |  |

**6 — HTTP body**

| # | Pri | Scenario | Expected | Automatable | Automation Notes |
| --- | --- | --- | --- | --- | --- |
| USR-BODY-001 | P1 | All required present, valid | 201 | Yes |  |
| USR-BODY-002a…c | P2 | `title` missing · blank · null | 400; `VALIDATION_ERROR` | Yes |  |
| USR-BODY-003a…e | P2 | `userId` missing · null · zero · non-existent (`99999`) · wrong type (`"one"`) | 400 (or 404 for non-existent, per contract); `VALIDATION_ERROR` | Yes |  |
| USR-BODY-004 | P2 | `title` oversized (e.g. 10 000 chars) | 400 or 413 per contract | Yes |  |
| USR-BODY-005 | P1 | Optional `body` omitted | 201 (accepted) | Yes |  |
| USR-BODY-006 | P3 | Unknown extra field in body | 201 or 400 per contract — no server crash | Partial | Expected code unconfirmed — assert once contract fixes accept-vs-reject |
| USR-BODY-007 | P2 | Entirely empty body `{}` / malformed JSON | 400; no crash | Yes |  |

**7 — Response fields**

| # | Pri | Scenario | Expected | Automatable | Automation Notes |
| --- | --- | --- | --- | --- | --- |
| USR-RESP-001 | P1 | Mandatory fields present on success | `id`, `userId`, `title` all non-null, non-empty; matches `schemas/post.json` | Yes |  |
| USR-RESP-002 | P1 | Status codes correct across cases | 201 / 400 / 401 / 403 / 405 / 415 as above | Yes |  |
| USR-RESP-003 | P2 | Error body shape on 400 | documented error schema (`code` + `message`), valid JSON | Yes |  |
| USR-RESP-004 | P1 | Created post persists | `GET /posts/{id}` and `GET /posts?userId=1` return the new post with the written fields | Partial | Sample API does not persist writes (`GET /posts/101` → 404); read-back asserted against a persisting environment only |
| USR-RESP-005 | P3 | Audit-log entry written on create | one audit record with `userId` + `id` | No | Side effect not exposed via API — manual check in the log aggregator |

Across this example: **Yes** = the bulk (framework code), **Partial** = USR-AUTHZ-002,
USR-AUTHZ-003, USR-AUTHN-003, USR-BODY-006, USR-RESP-004 (automatable slice coded,
manual/blocked slice to Xray), **No** = USR-RESP-005 (manual). The Partial and No rows are
the ones exported to the Xray CSV below.

In the published plan these roll up as: POS-*/BODY-* → §3 Schema (`SC-`) + §4 Functional
(`FT-`); MTHD-*/HDR-* → §4 Functional; AUTHZ-*/AUTHN-* → §8 Security; RESP-* → §3 response
contract + the expected-result cells throughout.

---

## Exporting cases to Xray (manual Tests)

Automatable (**Yes**) cases become framework code per `AUTOMATION_GUIDE.md`. The **No** and
**Partial** cases still need to exist and be executed — as **manual Tests in Xray**. Create
them by generating a CSV and importing it through Xray's Test Case Importer.

> **Rule:** both **No** and **Partial** cases go into the Xray CSV for manual testing. The
> CSV's `Automatable` field carries the true verdict (`No` or `Partial`) so the manual set
> stays distinguishable. (You may additionally include the `Yes` rows as a full inventory,
> marked `Automated = To be done later` — but the required manual export is No + Partial.)

### CSV format

Exactly 14 columns, **one row per test** (not per step), matching
`docs/test-plans/sample-users/sample-users-xray-testcases.csv`. Multi-line cells are
double-quoted with real newlines inside. Header row verbatim:

```
Issue ID,Test Type,Summary,Test Case (Description),Category,Priority,Data,Action,Expected Result,Automatable,Jira Link,Teams,Automated,Shareable with Partner/Customer
```

| Column | What to put |
| --- | --- |
| **Issue ID** | Sequential row number (`1`, `2`, `3`…). Map this as the **Test Case Identifier** at import. |
| **Test Type** | `Manual` |
| **Summary** | `[<TCID>]: <one-line summary>` — e.g. `[USR-RESP-005]: Audit-log entry written on create` |
| **Test Case (Description)** | `Verify: <what the test proves>` |
| **Category** | `Functional` · `Negative` · `Security` · `Non-Functional` · `E2E` · `Regression` |
| **Priority** | Jira priority **ID** (the sample uses `10004`). Confirm your project's High/Med/Low IDs and map P1/P2/P3 — don't assume. |
| **Data** | Tokens + concrete inputs, one per line (e.g. `Bearer token (SAMPLE_API_TOKEN)`, `userId`, field values). |
| **Action** | `Preconditions: …` then numbered steps (`1.`, `2.`…), one per line. |
| **Expected Result** | The observable expected outcome(s). |
| **Automatable** | `Yes` · `No` · `Partial` — the plan verdict, carried through. |
| **Jira Link** | Epic/story to link the Test to (e.g. `PROJ-101`). |
| **Teams** | Your team's value for this custom field (the sample uses `API-QE`). |
| **Automated** | Xray accepts only `To be done later` or `Not Applicable` here — it **rejects `No`** (import error). Use `To be done later` for the **Yes** inventory rows and for **Partial** rows (the automatable slice is still coming); use `Not Applicable` for **No** rows (never automatable). |
| **Shareable with Partner/Customer** | `Yes` · `No`. Set `No` for internal-mechanics tests (metric taxonomy, dead-letter/executor internals, log masking, ArchUnit, outbound wire contract). |

Example rows for two non-automatable cases from the worked example (USR-RESP-005 = No,
USR-AUTHZ-003 = Partial):

```csv
Issue ID,Test Type,Summary,Test Case (Description),Category,Priority,Data,Action,Expected Result,Automatable,Jira Link,Teams,Automated,Shareable with Partner/Customer
1,Manual,[USR-RESP-005]: Audit-log entry written on create,Verify an audit record is written when a post is created,Functional,10004,"Bearer token (SAMPLE_API_TOKEN, user 1)
userId=1
title=Sample title","Preconditions: user 1 exists; log aggregator access.
1. POST /posts with a valid userId and title.
2. Open the log aggregator and query for the create event.",One audit record is written containing userId and id.,No,PROJ-101,API-QE,Not Applicable,No
2,Manual,[USR-AUTHZ-003]: Cross-tenant token rejected,Verify a tenant A token cannot create a post for a tenant B user,Security,10004,"Bearer token (tenant A)
userId of a tenant B user","Preconditions: tenant A token minted; tenant B user exists.
1. POST /posts for the tenant B user using the tenant A token.",403 Forbidden; no post created.,Partial,PROJ-101,API-QE,To be done later,Yes
```

### Import steps

1. Jira → **Xray** → **Import** → **Test Case Importer**.
2. Upload the CSV.
3. Map **Issue ID** as the **Test Case Identifier** column; map the remaining columns to the
   matching Xray/Jira fields (Summary, Description, Category, Priority, Data/Action/Expected,
   and the custom fields Automatable / Automated / Teams / Shareable).
4. Set **Jira Link** so created Tests link to the epic; run the import.
5. Confirm the created Tests and add them to the relevant Test Set.

### File placement & generation

Store the CSV alongside the plan:
```
docs/test-plans/<service>/<service>-xray-testcases.csv
# e.g. docs/test-plans/sample-users/sample-users-xray-testcases.csv
```
Claude can generate this directly from the plan's `No` + `Partial` rows in the exact
14-column format above (one row per test, multi-line quoted `Data`/`Action`/`Expected
Result`, `Test Type=Manual`, `Teams=<your team>`, `Jira Link=<epic>`). It must **ask for the
project's priority IDs** rather than defaulting `10004`, and set `Shareable=No` on
internal-mechanics tests.

---

## Automation coverage & the `[Manual]` marker

Alongside the per-row **Automatable** column, published plans use two lighter conventions to
show what's automated — reflect both:

- **`[Manual]` inline marker.** Prefix a case's Test Summary with **`[Manual]`** when it's
  verified out-of-band (device E2E, logs/metrics, fault injection) and is *not* in the
  automated suite. It's the row-level shorthand for `Automatable = No`; the Automatable column
  is the precise source of truth, `[Manual]` is the at-a-glance flag.
- **An `Automation Coverage` section** (§11). States what's automated in
  `agentic_api_automation`, the shared code it reuses (the dynamic client in
  `src/main/java/client`, the shared hooks and `utils`, the generic response-field and
  JSON-schema steps — no duplication), the new code added under
  `src/main/java/api_stack/{helpers,step_definitions}/<service>`, and a **feature-file →
  dimension** table for `src/test/resources/api_stack/features/<service>/`. Everything is
  tagged **`@wip`** (out of the `@regression` nightly) **until the service is reachable in
  staging**, then promoted (and given the nightly ready tag, e.g. `@sample_ready`); add a
  ticket tag (`@PROJ-101`) on a file that maps to a specific story.

This section is the plan-side handshake with `TEST_PLAN_AUTOMATION_GUIDE.md`: it says exactly
which dimensions became code and which live in Xray. To run the result locally:
`environment=staging CUCUMBER_TAGS='@sample_users' ./gradlew apiRun`, then open
`target/api-report/index.html`.

---

## Publishing workflow — repo + team wiki

**1. File placement & naming.** Kebab-case service folder, descriptive filename:
```
docs/test-plans/<service>/<service>-test-plan.md
# e.g. docs/test-plans/sample-users/sample-users-test-plan.md
#      docs/test-plans/sample-users/sample-users-posts-v2-test-plan.md   (a later feature plan)
```
Multiple plans for one service share the folder. NFR/load plans are a **separate companion
file** (`<service>-nfr-test-plan.md`), not a section inside the functional plan. The Xray
CSV lives in the same folder (`<service>-xray-testcases.csv`).

**2. Title format.** Draft: `[Draft][Backend] <Service> API Test Plan`.
On finalise, drop `[Draft]`: `[Backend] <Service> API Test Plan (<TICKET-IDS>)`.

**3. Publish to your team wiki (optional)** — e.g. a Confluence space `<SPACE_KEY>` under a
`<QA docs>` parent page, via the Atlassian MCP or the REST API, with `contentFormat:
markdown` (renders tables, fenced code, and ticket URLs as smartlinks correctly).

| Parameter | Value |
| --- | --- |
| `cloudId` | `<your Atlassian cloud ID>` |
| `spaceId` | `<SPACE_KEY>`'s numeric ID |
| Parent (`<QA docs>`) `pageId` | `<parent page ID>` |
| `contentFormat` | `markdown` |

Keep these IDs in a local, untracked config — not in the repo. Caveats: `@mentions` in
markdown land as **plain text** — live mentions need account IDs. Wiki full-text searches on
common words return huge unrelated result sets; combine a distinctive token (feature code /
ticket key) with `title ~ "test plan"` to isolate QE pages.

**4. Backfill the URL.** After publishing, replace the draft blockquote in the `.md` with
the live source line:
```markdown
> Source: Team wiki — <SPACE_KEY> space, page <pageId>
> https://<your-site>/wiki/spaces/<SPACE_KEY>/pages/<pageId>/<slug>
```

**5. Keep them in sync.** Repo `.md` and the wiki page are the same document in two places.
On every substantive edit, update both and add a version message describing the change.

---

## How Claude should work on test plans (operating rules)

For future sessions where Claude is co-authoring a plan:

- **Use the pipeline when it fits.** `/api-feature` runs the four agents in order —
  **test-planner** (drafts the plan from the sources), **test-plan-reviewer** (checks it
  against this guide's DoD), **test-automator** (implements the Yes/Partial slices),
  **test-automation-reviewer** (reviews the code against `TEST_PLAN_AUTOMATION_GUIDE.md`).
  Each stage stops for the author's approval before the next.
- **Read before writing.** Open the design doc / story / contract directly; never reference a
  document you haven't read, and never invent field names or error codes. When the contract is
  silent, probe the live API and record what you saw as an Assumption.
- **Hold off on file creation until an explicit go-ahead.** Draft and refine in-chat first;
  write to the repo only when told.
- **Mark every case Automatable** (Yes/No/Partial) with a reason in Automation Notes, and
  when asked, **generate the Xray CSV** for the No + Partial rows in the exact 14-column
  format. Confirm the project's priority IDs rather than assuming `10004`.
- **Prefer surgical edits.** Use exact-match edits for changes to an existing plan; reserve
  whole-file writes for new plans. Match the existing text with **exact character fidelity**
  including em-dashes (—), arrows (→), middots (·).
- **Re-read file state before editing** — the author may change files between turns; don't
  assume a prior edit is still present.
- **Never write secrets or real identifiers into a plan.** Tokens come from env vars
  (`SAMPLE_API_TOKEN`); test data uses sample values, never real accounts, emails or phone
  numbers.
- **Ask before large restructures** (renumbering sections, removing a whole section). Batch
  related edits atomically.

---

## Quick reference

| Thing | Value |
| --- | --- |
| Repo test-plan root | `docs/test-plans/<service>/` |
| Plan filename pattern | `<service>-test-plan.md` (`<service>-<feature>-test-plan.md` for follow-ups) |
| Xray CSV filename pattern | `<service>-xray-testcases.csv` |
| Sample plan | `docs/test-plans/sample-users/sample-users-test-plan.md` |
| Case prefixes | by-type `SC-/FT-/IT-/CT-` · by-area `<AREA>-F/N/I/C##` · by-dimension `<SVC>-<DIM>-###` (e.g. `USR-POS-001`, `USR-AUTHN-002`, `USR-BODY-003`) |
| Priority | P1 positive (every ship) · P2 negative (error messages) · P3 one-time (run once) |
| Automatable | `Yes` (code) · `No` (manual → Xray) · `Partial` (both) — reason in Automation Notes |
| Xray CSV columns | Issue ID · Test Type · Summary · Test Case (Description) · Category · Priority · Data · Action · Expected Result · Automatable · Jira Link · Teams · Automated · Shareable with Partner/Customer |
| Xray import | Jira → Xray → Test Case Importer; map Issue ID as Test Case Identifier; link to epic |
| Export set | No + Partial cases (Yes optional, as inventory) |
| Tags | `@sample_users` · case-ID `@USR-POS-001` · `@PROJ-101` · `@wip` → `@regression` → `@sample_ready` · `@pending_dev_confirm` · `@not-automated` · `@p1`..`@p3` (optional) |
| Plan structure | by-test-type · by-endpoint · shared-dimensions-once |
| Automation coverage | §11 feature-file → dimension map; `[Manual]` flags non-automated rows |
| Estimation | 1 SP = 1 working day |
| Run | `environment=staging CUCUMBER_TAGS='@sample_users' ./gradlew apiRun` → `target/api-report/index.html` |
| Pipeline | `/api-feature` → test-planner → test-plan-reviewer → test-automator → test-automation-reviewer |
| Wiki publishing | optional — `<SPACE_KEY>` space, `<QA docs>` parent, `contentFormat: markdown` |
| Sister guides | `TEST_PLAN_AUTOMATION_GUIDE.md` (plan → suite) · `AUTOMATION_GUIDE.md` (framework mechanics) |

---
