# [Backend] Sample Users API — Test Plan (PROJ-101, PROJ-102)

> Source: Draft — sample plan for demonstration (not published)
> Governing design: DESIGN-1 — Sample Users API (hypothetical), contract `docs/contracts/users-openapi.yaml` (hypothetical)

| Manager | Developer(s) | QE Engineer(s) | Test Plan Creator(s) | Creation Date |
| --- | --- | --- | --- | --- |
| `<manager>` | `<developer>` | `<QE engineer>` | `<plan author>` | 2026-12-14 |

**Priority legend:** **P1** = positive / happy-path, tested every ship · **P2** = negative, error-message verification · **P3** = one-time, validated once and not re-run.
**Automatable:** Yes = framework code · No = manual Test in Xray · Partial = automatable slice coded, manual slice in Xray.

## 1.0 Overview

The Sample Users API serves a read-only directory of users and a posts resource that users can
create, replace, patch and delete. It is backed here by the public JSONPlaceholder service,
which **fakes writes** (it echoes the request and never persists).

**QE bar:** every read returns the contract shape (JSON schema) with correct filtering and
404 for unknown ids; every write returns the documented status and echoes the request; invalid
requests are rejected with the contract's 4xx and are never accepted silently.

Primary endpoints: `GET /users`, `GET /users/{id}`, `GET /posts?userId={id}`, `POST /posts`,
`PUT /posts/{id}`, `PATCH /posts/{id}`, `DELETE /posts/{id}`.

## 2.0 Scope and Direction

### 2.1 Product Requirements and Related Docs
| Type | Document |
| --- | --- |
| Governing Design | DESIGN-1 (hypothetical) |
| API definition (OpenAPI) | `docs/contracts/users-openapi.yaml` (hypothetical) |
| Dev stories | PROJ-101 (user reads), PROJ-102 (post writes) |
| QE task | PROJ-103 (hypothetical) |
| API Endpoints | **CI:** https://jsonplaceholder.typicode.com **Staging:** https://jsonplaceholder.typicode.com **Prod:** n/a |

### 2.2 QE Estimation
| Component | Estimation |
| --- | --- |
| Test Plan — Staging | 0.5 d |
| Test Execution — Staging | 0.5 d |
| Test Plan — Prod | n/a |
| Test Execution — Prod | n/a |

### 2.3 Scope of Testing
**2.3.1 What is Tested**
- User list, user by id, posts filtered by user (PROJ-101)
- Post create / replace / patch / delete (PROJ-102)
- Response schema, not-found behaviour, request-body and Content-Type validation

**2.3.2 What is Not Tested**
- Authentication / authorization — the sample API is public (see §8; N/A, not empty features)
- Persistence after writes — the backend fakes writes (§5, manual on a real backend)
- Performance — out of scope for the sample (§7)

### 2.4 Test Dependencies
- Public internet access to the sample host. No secrets required; `SAMPLE_API_TOKEN` is optional and only demonstrates the bearer-header path.
- Seeded data: 10 users (ids 1–10), 100 posts (ids 1–100). The next created post id is 101.

### 2.5 Test Approach
- **Schema:** validate every user against `src/test/resources/api_stack/schemas/user.schema.json`.
- **Functional:** positive per endpoint, boundaries of the seeded id range, body and header negatives.
- **Integration:** create → read-back chain (manual: the backend does not persist).
- **Regression:** the full positive and response-field set runs nightly via `@sample_ready`.

## 3.0 API Schema Testing

### Endpoint: `GET /users`, `GET /users/{id}`
Response contract: `{ id:int, name, username, email, phone, website: string, address{street,suite,city,zipcode,geo{lat,lng}}, company{name,catchPhrase,bs} }`

| # | Pri | Schema Check | Expected | Automatable | Automation Notes |
| --- | --- | --- | --- | --- | --- |
| USR-RESP-001 | P1 | Every user in `GET /users` matches the user schema | All 10 items valid | Yes | `07_…response_fields` |
| USR-RESP-002 | P2 | `GET /users/1` matches the user schema | Valid | Yes | `07_…response_fields` |

## 4.0 API Functional Testing

### 4.1 Happy Path — reads (PROJ-101)
| # | Pri | Scenario | Expected | Automatable | Automation Notes |
| --- | --- | --- | --- | --- | --- |
| USR-POS-001 | P1 | List users | 200, JSON, 10 users | Yes | |
| USR-POS-002a | P1 | Get user id 1 (lower boundary) | 200, `id`=1, non-empty `email` | Yes | Scenario Outline |
| USR-POS-002b | P1 | Get user id 5 | 200, `id`=5 | Yes | |
| USR-POS-002c | P1 | Get user id 10 (upper boundary) | 200, `id`=10 | Yes | |
| USR-POS-003 | P2 | Filter posts by `userId=3` | 200; every post has `userId`=3 | Yes | |

### 4.2 Happy Path — writes (PROJ-102)
| # | Pri | Scenario | Expected | Automatable | Automation Notes |
| --- | --- | --- | --- | --- | --- |
| USR-POS-004 | P1 | Create a valid post | 201; echoes title/body/userId; `id`=101 | Yes | |
| USR-POS-005 | P2 | Replace post 1 (PUT) | 200; new title returned | Yes | |
| USR-POS-006 | P2 | Patch post 1 title | 200; `title` updated | Yes | |
| USR-POS-007 | P2 | Delete post 1 | 200; `{}` | Yes | |

### 4.3 HTTP headers — Content-Type on `POST /posts`
| # | Pri | Scenario | Expected | Automatable | Automation Notes |
| --- | --- | --- | --- | --- | --- |
| USR-HDR-001a | P2 | No Content-Type header | 415 (contract) | Yes | `@wip @pending_dev_confirm` — OQ-2 |
| USR-HDR-001b | P2 | `Content-Type: text/plain` | 415 (contract) | Yes | as above |
| USR-HDR-001c | P2 | `Content-Type: application/octet-stream` | 415 (contract) | Yes | as above |

### 4.4 Request Validation — 4xx (atomic sub-IDs)
| # | Pri | Scenario | Expected | Automatable | Automation Notes |
| --- | --- | --- | --- | --- | --- |
| USR-BODY-001a | P2 | `title` missing | 400 | Yes | `@wip @pending_dev_confirm` — OQ-1 |
| USR-BODY-001b | P2 | `title` blank | 400 | Yes | as above |
| USR-BODY-001c | P2 | `title` null | 400 | Yes | as above |
| USR-BODY-001d | P2 | `body` missing | 400 | Yes | as above |
| USR-BODY-001e | P2 | `userId` missing | 400 | Yes | as above |
| USR-BODY-001f | P2 | `userId` null | 400 | Yes | as above |
| USR-BODY-002a | P2 | Truncated JSON body | 400 | Yes | `@wip` — backend returns 500 (OQ-1) |
| USR-BODY-002b | P2 | Non-JSON body | 400 | Yes | as above |

### 4.5 Not found
| # | Pri | Scenario | Expected | Automatable | Automation Notes |
| --- | --- | --- | --- | --- | --- |
| USR-RESP-003a | P1 | User id 0 (below range) | 404, `{}` | Yes | |
| USR-RESP-003b | P1 | User id 11 (above range) | 404, `{}` | Yes | |
| USR-RESP-003c | P2 | User id 99999 | 404, `{}` | Yes | |
| USR-RESP-003d | P2 | User id `abc` | 404, `{}` | Yes | |
| USR-RESP-003e | P2 | User id `-1` | 404, `{}` | Yes | |

## 5.0 API Integration Testing
| # | Pri | Test Summary | Expected | Automatable | Automation Notes |
| --- | --- | --- | --- | --- | --- |
| USR-RESP-004 | P3 | [Manual] Create a post, then read it back by id | `GET /posts/{id}` returns the created fields | No | Backend fakes writes; run against a real backend. In Xray CSV. |

## 6.0 Configuration Testing
N/A — no feature flags. Both `staging:` and `ci:` blocks in `config.yml` point at the same host.

## 7.0 Simple Performance Testing
Out of scope for the sample.

## 8.0 Security Testing
### 8.1 Authentication & Authorization
N/A — the sample API is public. On a real service this section holds the AUTHN (missing /
blank / malformed / expired / wrong-scheme token → 401) and AUTHZ (cross-user / cross-tenant →
403) cases; see `TEST_PLAN_GUIDE.md` §"The methodology — the 7 dimensions".

## 9.0 Regression Testing
All `Yes` cases outside `@wip` run nightly via `(@regression or @sample_ready) and not @wip and not @not-automated`.

## 10.0 Business Requirements Validation / Open Questions
| Question / Requirement | Owner | Status | Comments |
| --- | --- | --- | --- |
| OQ-1: What does `POST /posts` return for a missing/blank/null required field or malformed JSON? Contract says 400. | `<developer>` | OPEN | Observed: fake backend returns 201 for field cases and 500 for malformed JSON. Cases stay `@wip`. |
| OQ-2: Is a missing/non-JSON Content-Type rejected with 415? | `<developer>` | OPEN | Observed: accepted. Cases stay `@wip`. |

### Traceability matrix
| Requirement | Source | Case IDs |
| --- | --- | --- |
| List users | PROJ-101 | USR-POS-001, USR-RESP-001 |
| Get user by id | PROJ-101 | USR-POS-002a–c, USR-RESP-002, USR-RESP-003a–e |
| Filter posts by user | PROJ-101 | USR-POS-003 |
| Create post | PROJ-102 | USR-POS-004, USR-HDR-001a–c, USR-BODY-001a–f, USR-BODY-002a–b, USR-RESP-004 |
| Replace / patch / delete post | PROJ-102 | USR-POS-005, USR-POS-006, USR-POS-007 |

### Entry / Exit criteria
- **Entry:** sample host reachable from the runner; plan reviewed.
- **Exit:** all P1 cases pass in staging and CI; every failure classified (test bug / product behaviour / environment); open questions recorded.

## 11.0 Automation Coverage
Automated in `agentic_api_automation`, reusing the dynamic client (`src/main/java/client`), the
shared hooks and `utils`, and the generic response-field steps (`api_stack/step_definitions/common/CommonSteps.java`).
New code: `api_stack/helpers/users/UsersHelper.java`, `api_stack/step_definitions/users/UsersSteps.java`,
`src/test/resources/api_stack/schemas/user.schema.json`.

| Feature file | Dimension | Notes |
| --- | --- | --- |
| `01_sample_users_positive.feature` | Positive | USR-POS-001…007 — `@sample_ready` |
| `05_sample_users_http_headers.feature` | HTTP headers | USR-HDR-001 — `@wip @pending_dev_confirm` |
| `06_sample_users_http_body.feature` | HTTP body | USR-BODY-001/002 — `@wip @pending_dev_confirm` |
| `07_sample_users_response_fields.feature` | Response fields | USR-RESP-001…003 `@sample_ready`; USR-RESP-004 `@not-automated` |

Authorization (02), authentication (03) and HTTP methods (04) are N/A for the public sample API.

**Coverage:** 28 cases — 27 automatable (Yes; 11 held at `@wip` pending OQ-1/OQ-2), 1 manual (No). Run locally:
`environment=staging CUCUMBER_TAGS='@sample_users' ./gradlew apiRun`.
