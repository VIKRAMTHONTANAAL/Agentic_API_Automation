# Sample API Automation — Test Authoring Guide

> How to add API tests for **any** service to the `agentic_api_automation` framework.
> Follow this whenever you onboard a new service or endpoint. The `users` suite (against the
> public JSONPlaceholder API) is the canonical worked example — copy its patterns.
>
> Framework: Java 17 · Gradle 8.4 (wrapper) · Cucumber 7 · TestNG · REST Assured 5 · Allure.

---

## Mental model

This framework is **config-driven and dynamic** — you do not hand-write a REST client
per endpoint. Every endpoint is declared as data in `config.yml`, registered once at
startup as a named closure, then invoked by name.

```
config.yml              → declares host + endpoint (methodName / url / methodType)
Hooks.setup()           → registers each endpoint as a callable, keyed by methodName
Helper (*.java)         → builds headers + body, calls the endpoint by methodName
StepDefinition (*.java) → Cucumber glue (@Given / @When / @Then)
*.feature               → the scenarios
request_payload.json    → request bodies as {{placeholder}} templates
```

Throughout this guide, replace `<service>` / `<Service>` with your service name (e.g.
`users` / `Users`). Keep naming consistent — snake_case for config keys, methodNames,
packages, and feature folders; PascalCase for Java classes.

**Layout is inverted.** Shared framework code lives in sibling packages under
`src/main/java` (`client/`, `deserializers/`, `hooks/`, `utils/`), and service-specific
hooks, helpers and step definitions live under `src/main/java/api_stack/` — not under
`src/test`. `src/test/java` holds only the Cucumber runner
(`test_runner/TestRunner.java`); `src/test/resources/api_stack/` holds features, data
and schemas.

---

## Step 1 — Declare the host and endpoints in `config.yml`

File: `src/test/resources/api_stack/data/config.yml` (path is read from
`filePath.properties` by the shared `hooks/Hooks.java`).

Add to **both** the `staging:` and `ci:` blocks. The framework selects one via the
`environment` env var (default `staging`); miss the `ci:` block and CI runs break.

Under `host:`

```yaml
# add to the staging block, and again to the ci block (with the ci base URL)
<service>: https://<service>.staging.example.com
```

Under `endpoints:` (identical in both env blocks)

```yaml
<service>:
  base_namespace: ""
  apis:
    - methodName: get_<things>              # unique lookup key
      url: /<things>
      methodType: GET                       # GET | POST | PUT | PATCH | DELETE
    - methodName: get_<thing>_by_id
      url: "/<things>/{id}"                 # {} segments are path params
      methodType: GET
    - methodName: create_<thing>
      url: /<things>
      methodType: POST
```

The canonical example, as it appears in the sample repo:

```yaml
environments:
  staging:
    host:
      jsonplaceholder: https://jsonplaceholder.typicode.com
    endpoints:
      users:
        base_namespace: ""
        apis:
          - { methodName: get_users,         url: /users,              methodType: GET }
          - { methodName: get_user_by_id,    url: "/users/{id}",       methodType: GET }
          - { methodName: get_posts_by_user, url: "/posts?userId={id}", methodType: GET }
          - { methodName: create_post,       url: /posts,              methodType: POST }
          - { methodName: update_post,       url: "/posts/{id}",       methodType: PUT }
          - { methodName: patch_post,        url: "/posts/{id}",       methodType: PATCH }
          - { methodName: delete_post,       url: "/posts/{id}",       methodType: DELETE }
    secrets:
      sample_api_token: ""
  ci:
    # same host / endpoints / secrets shape as staging
```

Multiple HTTP verbs on the same path go under one endpoint block as separate `apis`
entries with distinct `methodName`s (see `update_post` / `patch_post` / `delete_post`,
all on `/posts/{id}`).

**How this layer works:** `ClientHelper` reads this via the `Config` deserializer
(`ymlReader` loads the YAML). `host` maps a logical name to a base URI; each endpoint holds
a list of `apis`, each with a unique `methodName` (the lookup key used later), a `url`
(with optional `{}` path params), and an HTTP `methodType`. `base_namespace` is a prefix
prepended to every `url` in that block — usually empty.

**Secrets** sit in the per-environment `secrets:` block **as blank values only** — they are
a fallback. Real values come from environment variables (see *Authentication patterns*).

---

## Step 2 — Add request payload templates to `request_payload.json`

File: `src/test/resources/api_stack/data/request_payload.json`

Only needed for methods with a request body. Define one key per body shape:

```json
"create_post": {
  "title":  "{{title}}",
  "body":   "{{body}}",
  "userId": "{{userId}}"
},
"update_post": {
  "id":     "{{id}}",
  "title":  "{{title}}",
  "body":   "{{body}}",
  "userId": "{{userId}}"
},
"patch_post_title": {
  "title": "{{title}}"
}
```

**How this layer works — plus two rules that trip people up:**
`JsonReader.extractJsonData()` loads the named key and substitutes `{{token}}` values.

1. **Booleans and integers must be quoted in the template.** `JsonReader` wraps *only*
   `Boolean`/`Integer` param values' placeholders in quotes before replacing — so write
   `"{{someFlag}}"` and `"{{userId}}"` **quoted**. After substitution the quotes are
   consumed and the JSON renders a raw `true`/`false`/`42`. Leaving them unquoted
   produces invalid JSON. (See `create_post`'s `userId`.)
2. **Substitution cannot remove a field.** If a field is optional and a case needs it
   absent, create a second payload key without that line and have the helper pick the
   right key (rather than trying to blank the value). `patch_post_title` is an example
   of a deliberately partial shape.

---

## Step 3 — Register the methods (inside the helper)

Registration happens in the helper, right before each call:

```java
client.createDynamicMethod("jsonplaceholder", "users", new String[]{id}); // host key, endpoint group, path params
Response r = client.executeApiMethod("get_user_by_id", spec);
```

**How this layer works:** `createDynamicMethod(host, endpoint, params)` resolves the base URI
and the endpoint group from `config.yml`, substitutes `params` (in order) into the
`{placeholders}` of each URL, and stores one lambda per `methodName` in a static
`ConcurrentHashMap`. `executeApiMethod("get_user_by_id", spec)` then looks up that lambda
and runs the request spec through it. Path values are baked in at registration, which is
why the helper re-registers before every call that needs a different id. Scenario state is
cleared by the `@After` hook in `src/main/java/api_stack/hooks/Hooks.java`, so nothing leaks
between scenarios. (Process-level setup, loading `filePath.properties`, lives in the shared
`hooks/Hooks.java`.)

> **Framework behaviour:** `executeApiMethod` **auto-retries a 5xx up to 5 times, but only
> for idempotent verbs (GET / PUT / DELETE / HEAD / OPTIONS)**. POST and PATCH are never
> retried: re-issuing a non-idempotent request after a transient 5xx (e.g. a 504 returned
> *after* the origin already applied the write) double-submits and can turn a real success
> into a spurious failure. "Called only once" assertions on idempotent verbs must still
> account for the framework re-firing the request.

---

## Step 4 — Create the helper

File: `src/main/java/api_stack/helpers/<service>/<Service>Helper.java`

One method per endpoint. Each builds headers, builds the body via `JsonReader`, wraps
them into a `RequestSpecification` via `context.requestSetup(...)`, and delegates to
`executeApiMethod` using the `methodName` from config.

```java
package api_stack.helpers.users;

import client.Client;
import client.ClientFactory;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import utils.JsonReader;
import utils.RequiredEnv;
import utils.TestContext;

import java.util.HashMap;
import java.util.Map;

public class UsersHelper {

    private final TestContext context;
    private final Client client;

    public UsersHelper(TestContext context) {
        this.context = context;
        this.client  = ClientFactory.execution();
    }

    /** GET /users */
    public Response getUsers() {
        return call("get_users", null, defaultHeaders(), null);
    }

    /** GET /users/{id} */
    public Response getUserById(String id) {
        return call("get_user_by_id", id, defaultHeaders(), null);
    }

    /** POST /posts */
    public Response createPost(String title, String body, int userId) {
        Map<String, Object> params = new HashMap<>();
        params.put("title",  title);
        params.put("body",   body);
        params.put("userId", userId);   // Integer -> JsonReader renders it unquoted
        String payload = JsonReader.extractJsonData("request_payload.json", "create_post", params);
        return call("create_post", null, defaultHeaders(), payload);
    }

    /** Accept header, plus a bearer token only when SAMPLE_API_TOKEN is set. */
    private Map<String, Object> defaultHeaders() {
        Map<String, Object> h = new HashMap<>();
        h.put("Accept", "application/json");
        String token = RequiredEnv.optional("SAMPLE_API_TOKEN");
        if (token != null) h.put("Authorization", "Bearer " + token);
        return h;
    }

    /** Register (with path params), build the spec, execute, record the response. */
    private Response call(String methodName, String pathParam, Map<String, Object> headers, String body) {
        client.createDynamicMethod("jsonplaceholder", "users", pathParam == null ? null : new String[]{pathParam});
        RequestSpecification spec = context.requestSetup(headers, body == null ? "" : body);
        Response response = client.executeApiMethod(methodName, spec);
        context.setResponse(response);
        return response;
    }
}
```

`requestSetup` attaches the `RequestAssuredFilter` (Allure request/response logging, with
sensitive headers and fields masked) and the content type. Helpers live *outside* the
Cucumber glue path — they are plain classpath code.

**When several verbs share a shape**, use an enum to map operation → methodName +
payloadKey instead of near-duplicate methods (e.g. a `PostOp` enum with
`CREATE(create_post, create_post)`, `UPDATE(update_post, update_post)`,
`PATCH(patch_post, patch_post_title)`).

**Response shape checks** use `utils.ResponseSpecs`: `getGenericResponseSpec(schemaPath)`
builds a REST Assured `ResponseSpecification` asserting a 2xx status, a sane response
time, and (optionally) a JSON schema plus expected headers / body values. Apply it with
`response.then().spec(...)`. Schemas live in `src/test/resources/api_stack/schemas/`
(e.g. `user.schema.json`). `ResponseHandler` and `LogHelper` cover extraction and logging.

---

## Step 5 — Create step definitions

File: `src/main/java/api_stack/step_definitions/<service>/<Service>Steps.java`

```java
package api_stack.step_definitions.users;

import api_stack.helpers.users.UsersHelper;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import io.restassured.response.Response;
import org.testng.Assert;
import utils.TestContext;

public class UsersSteps {

    private final TestContext context;
    private final UsersHelper api;

    public UsersSteps(TestContext context) {
        this.context = context;
        this.api     = new UsersHelper(context);
    }

    @When("I request the users list from the sample API")
    public void getUsers() { api.getUsers(); }          // the helper records the response

    @When("I request user {string} from the sample API")
    public void getUser(String id) { api.getUserById(id); }

    @Then("the sample API response status should be {int}")
    public void assertStatus(int expected) {
        Response r = context.getResponseOrFail();
        Assert.assertEquals(r.getStatusCode(), expected,
                "sample API status mismatch. Body: " + r.getBody().asString());
    }
}
```

**Cucumber glue is a single global namespace** (`glue = api_stack.step_definitions` covers
every subpackage). Two consequences:

- **Service-specific steps must be namespaced.** Phrase status/action steps with the
  service name (`the sample API response status should be ...`, `... from the sample API`)
  so they do not collide with another service's step of the same shape — a clash throws
  `DuplicateStepDefinition` at startup.
- **Reuse the shared generic steps; do not redefine them.** Service-agnostic steps such as
  `I should see the (.*) field to be "(.*)" in the response` and
  `the response should contain a non-empty (.*) field` are defined **once** and used
  directly from any feature. If two classes define the same regex, the whole suite fails
  to start.

`TestContext` is injected by PicoContainer and holds thread-local `session` / `response`,
so it is the same instance shared across the helper and step class within a scenario, and
safe under `threads=N`. Use `context.setSession(key, value)` to carry state (tokens, IDs)
between steps, and `context.getResponseOrFail()` in `@Then` steps for a clear error when a
prior `@When` did not record a response.

---

## Step 6 — Add feature files

Directory: `src/test/resources/api_stack/features/<service>/`

```gherkin
@sample_users @regression
Feature: 01 - Sample Users - Positive

  @USR-POS-001 @p1
  Scenario: The users list is returned
    When I request the users list from the sample API
    Then the sample API response status should be 200
    And the response should contain a non-empty email field

  @USR-POS-002 @p2
  Scenario: An unknown user is not found
    When I request user "9999" from the sample API
    Then the sample API response status should be 404
```

**How this layer works:** Tags drive selection. The `apiRun` Gradle task passes
`CUCUMBER_TAGS` straight to Cucumber `--tags` and adds no exclusions of its own; the
nightly workflow uses `(@regression or @sample_ready) and not @wip and not @not-automated`.
Tag each feature `@<service> @regression` (or the service's ready tag) so it is
selectable both ways. Numbered filename prefixes (`01_`, `02_`) control execution and
reading order.

**Tag lifecycle:** a scenario that cannot pass yet (endpoint not deployed, open question,
missing fixture) is tagged **`@wip`** and stays out of the nightly. Once it passes against
staging, drop `@wip` and add the ready tag (`@sample_ready`) so the nightly picks it up.
`@not-automated` marks documented manual cases; `@pending_dev_confirm` marks scenarios
waiting on a behaviour decision. Note that these exclusions live **only** in the nightly's
default expression — a manual run with a custom `cucumber_tags` can still select them.

---

## Step 7 — Run it

```bash
environment=staging CUCUMBER_TAGS='@sample_users' ./gradlew apiRun
```

- `environment` selects the config block (`staging` / `ci`).
- `CUCUMBER_TAGS` selects the scenarios (`@sample_users`, `@regression`, or an expression).
- Optional `threads=N` for parallel scenario execution.
- Compile-only check (no run): `./gradlew testClasses`.

The task generates the Allure report afterward at `target/api-report/index.html`. This is
best-effort: if the `allure` CLI is not on `PATH` the report is skipped with a console note
and only raw results are kept — a missing report is not a failure.

Gradle 8.4 itself only *launches* on JDK ≤ 20, while the test JVM uses a JDK 17 toolchain.
Simplest: run Gradle on JDK 17.

In CI, `.github/workflows/nightly-tests.yml` runs the nightly expression above on a
schedule and exposes `workflow_dispatch` inputs `environment` and `cucumber_tags` for
manual runs.

---

## Authentication patterns available

Pick the pattern the service actually requires — do not add auth a service does not need.
(JSONPlaceholder itself is unauthenticated; the patterns below are how to extend the
framework for a real service.)

| Pattern | When | Shape |
| --- | --- | --- |
| **None** | Public / read-only demo APIs | plain `acceptJson()` headers |
| **Static bearer token** | A pre-issued API token | `Authorization: Bearer ${SAMPLE_API_TOKEN}` added in the helper |
| **OAuth2 client credentials** | Service-to-service calls behind an auth server | a `<Service>TokenHelper` exchanges client id/secret for an `access_token` |
| **HMAC-SHA256 signing** | Signed partner / webhook-style calls | a signing helper computes the signature header per request |
| **Cached token across scenarios** | Avoid re-minting per scenario | process-wide cache in the token helper (thread-safe, auto-refresh before expiry) |

**Secrets are read from environment variables, never hard-coded**, via
`utils.RequiredEnv.get("SAMPLE_API_TOKEN")`, with the selected environment's `config.yml`
`secrets:` block (left **blank** in the repo) as the fallback. `RequiredEnv` fails fast with
guidance when a required value is missing. `RequestAssuredFilter` masks `Authorization`
and token-like fields in Allure logs.

---

## Framework rules checklist

- [ ] Config added to **both** `staging:` and `ci:` blocks.
- [ ] Booleans/integers in payload templates are **quoted** placeholders.
- [ ] Optional-absent fields handled with a separate payload key, not a blank value.
- [ ] Endpoint registered in `Hooks.setup()`.
- [ ] Service-specific step regex is **namespaced**; generic field/assertion steps are **reused**, not redefined.
- [ ] Feature files tagged `@<service>` + `@regression` / ready tag; not-yet-passing work tagged `@wip`.
- [ ] Secrets read via `RequiredEnv` from env vars — YAML fallbacks left blank, nothing committed.
- [ ] Idempotency/retry assertions account for the built-in **5xx auto-retry (×5, idempotent verbs only)**.

---

## Layer reference

| Layer | File | Role |
| --- | --- | --- |
| Config | `src/test/resources/api_stack/data/config.yml` | Host + endpoint declarations (per env) + blank secret fallbacks |
| Payload | `src/test/resources/api_stack/data/request_payload.json` | `{{placeholder}}` body templates |
| Schemas | `src/test/resources/api_stack/schemas/*.schema.json` | JSON schemas for `ResponseSpecs` |
| Bootstrap | `src/main/java/hooks/Hooks.java` | Loads `filePath.properties` (config + data paths) |
| Registration | `src/main/java/api_stack/hooks/Hooks.java` | Registers endpoints at startup; clears `TestContext` after each scenario |
| Helper | `src/main/java/api_stack/helpers/<service>/<Service>Helper.java` | One method per endpoint |
| Step defs | `src/main/java/api_stack/step_definitions/<service>/<Service>Steps.java` | Cucumber glue |
| Features | `src/test/resources/api_stack/features/<service>/*.feature` | Scenarios |
| Runner | `src/test/java/test_runner/TestRunner.java` / `apiRun` Gradle task | Executes tagged scenarios |
| Context | `src/main/java/utils/TestContext.java` | Thread-local session + response, request setup |
| Client | `src/main/java/client/ClientHelper.java` | Dynamic method registry, 5xx retry (idempotent verbs) |
| Templating | `src/main/java/utils/JsonReader.java` | `{{placeholder}}` substitution |
| Response checks | `src/main/java/utils/ResponseSpecs.java` | Reusable `ResponseSpecification`s (status, schema, body) |
| Logging | `src/main/java/utils/RequestAssuredFilter.java` | Allure request/response attachments with masking |

---

## Worked examples in the repo

- **users** — the canonical suite: GET list / by id / posts-by-user, and POST / PUT / PATCH /
  DELETE on posts. Shows path params, quoted integer placeholders, a partial payload shape
  (`patch_post_title`), schema validation with `user.schema.json`, and namespaced steps.

Copy it and adapt.
