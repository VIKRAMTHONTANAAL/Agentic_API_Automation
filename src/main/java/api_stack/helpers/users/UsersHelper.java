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

/**
 * Helper for the sample "users" service (public JSONPlaceholder API).
 *
 * <p>Helpers own the HOW (which config.yml method, which payload template, which headers);
 * step definitions own the WHAT (Gherkin wording + assertions). Every call records its
 * response on the thread-local {@link TestContext}.
 */
public class UsersHelper {

    private static final String HOST = "jsonplaceholder";
    private static final String ENDPOINT_GROUP = "users";
    private static final String PAYLOADS = "request_payload.json";

    private final TestContext context;
    private final Client client;

    public UsersHelper(TestContext context) {
        this.context = context;
        this.client = ClientFactory.execution();
    }

    // ---------------------------------------------------------------- reads

    public Response getUsers() {
        return call("get_users", null, defaultHeaders(), null);
    }

    public Response getUserById(String id) {
        return call("get_user_by_id", id, defaultHeaders(), null);
    }

    public Response getPostsByUser(String userId) {
        return call("get_posts_by_user", userId, defaultHeaders(), null);
    }

    // ---------------------------------------------------------------- writes

    public Response createPost(String title, String body, int userId) {
        Map<String, Object> params = new HashMap<>();
        params.put("title", title);
        params.put("body", body);
        params.put("userId", userId);   // Integer → JsonReader strips the quotes around {{userId}}
        String payload = JsonReader.extractJsonData(PAYLOADS, "create_post", params);
        return call("create_post", null, defaultHeaders(), payload);
    }

    public Response updatePost(int id, String title, String body, int userId) {
        Map<String, Object> params = new HashMap<>();
        params.put("id", id);
        params.put("title", title);
        params.put("body", body);
        params.put("userId", userId);
        String payload = JsonReader.extractJsonData(PAYLOADS, "update_post", params);
        return call("update_post", String.valueOf(id), defaultHeaders(), payload);
    }

    public Response patchPostTitle(int id, String title) {
        Map<String, Object> params = new HashMap<>();
        params.put("title", title);
        String payload = JsonReader.extractJsonData(PAYLOADS, "patch_post_title", params);
        return call("patch_post", String.valueOf(id), defaultHeaders(), payload);
    }

    public Response deletePost(int id) {
        return call("delete_post", String.valueOf(id), defaultHeaders(), null);
    }

    /** Raw body (possibly malformed) — for the body-dimension negative cases. */
    public Response createPostRaw(String rawBody) {
        return call("create_post", null, defaultHeaders(), rawBody);
    }

    /**
     * Create-post body with one field missing / blank / null — the body-matrix cases.
     * Built as a map so a field can be truly ABSENT (a template placeholder cannot remove a key).
     */
    public Response createPostWithField(String field, String state) {
        Map<String, Object> body = new java.util.LinkedHashMap<>();
        body.put("title", "matrix title");
        body.put("body", "matrix body");
        body.put("userId", 1);
        switch (state) {
            case "missing": body.remove(field); break;
            case "blank":   body.put(field, "   "); break;
            case "null":    body.put(field, null); break;
            case "empty":   body.put(field, ""); break;
            default: throw new IllegalArgumentException("Unknown field state: " + state);
        }
        try {
            String json = new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(body);
            return call("create_post", null, defaultHeaders(), json);
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Negative-axis helper: every request facet is raw and varies ONE axis per scenario.
     * <ul>
     *   <li>{@code rawAuth} / {@code rawAccept} — null omits the header; anything else is sent verbatim.</li>
     *   <li>{@code rawContentType} — null sends NO Content-Type; anything else is sent exactly.</li>
     *   <li>{@code rawBody} — sentinels: {@code EMPTY} → "", {@code BLANK} → whitespace,
     *       {@code NADA} → no body; anything else verbatim (malformed JSON, wrong types).</li>
     * </ul>
     */
    public Response execute(String methodName, String rawAuth, String rawAccept, String rawContentType, String rawBody) {
        Map<String, Object> headers = new HashMap<>();
        if (rawAuth != null)   headers.put("Authorization", rawAuth);
        if (rawAccept != null) headers.put("Accept", rawAccept);

        String body;
        switch (rawBody == null ? "NADA" : rawBody) {
            case "EMPTY": body = ""; break;
            case "BLANK": body = "   "; break;
            case "NADA":  body = null; break;
            default:      body = rawBody;
        }

        client.createDynamicMethod(HOST, ENDPOINT_GROUP);
        RequestSpecification spec = (rawContentType == null)
                ? context.requestSetupNoContentType(headers, body)
                : context.requestSetupWithContentType(headers, body, rawContentType);
        Response response = client.executeApiMethod(methodName, spec);
        context.setResponse(response);
        return response;
    }

    // ---------------------------------------------------------------- plumbing

    /**
     * Optional bearer token. The public sample API needs none; a real service would use
     * {@code RequiredEnv.get(...)} to fail fast when the secret is missing.
     */
    private Map<String, Object> defaultHeaders() {
        Map<String, Object> headers = new HashMap<>();
        headers.put("Accept", "application/json");
        String token = RequiredEnv.optional("SAMPLE_API_TOKEN");
        if (token != null) {
            headers.put("Authorization", "Bearer " + token);
        }
        return headers;
    }

    private Response call(String methodName, String pathParam, Map<String, Object> headers, String body) {
        client.createDynamicMethod(HOST, ENDPOINT_GROUP, pathParam == null ? null : new String[]{pathParam});
        RequestSpecification spec = context.requestSetup(headers, body == null ? "" : body);
        Response response = client.executeApiMethod(methodName, spec);
        context.setResponse(response);
        return response;
    }
}
