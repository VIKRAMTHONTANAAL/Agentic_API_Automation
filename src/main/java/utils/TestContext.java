package utils;

import io.restassured.RestAssured;
import io.restassured.config.EncoderConfig;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

import java.util.HashMap;
import java.util.Map;

/**
 * Per-scenario state, injected into steps and helpers by Cucumber PicoContainer.
 *
 * <p>Session data and the last response are ThreadLocal so scenarios can run in parallel
 * ({@code threads=N}) without sharing state. {@code api_stack.hooks.Hooks} clears it after
 * every scenario.
 */
public class TestContext {

    public static final String contentType = "application/json";
    private final ThreadLocal<Map<String, Object>> session = ThreadLocal.withInitial(HashMap::new);
    private final ThreadLocal<Response> response = new ThreadLocal<>();

    public Map<String, Object> getSession() {
        return session.get();
    }

    public void setSession(String key, Object value) {
        session.get().put(key, value);
    }

    public Response getResponse() {
        return response.get();
    }

    /**
     * Use in Then steps: fails with a clear message instead of a NullPointerException when the
     * preceding When step threw before recording a response.
     */
    public Response getResponseOrFail() {
        Response res = response.get();
        if (res == null) {
            throw new IllegalStateException("No response captured for this thread. The preceding When step "
                    + "either did not run or threw before recording a response — check the earlier step output.");
        }
        return res;
    }

    public void setResponse(Response res) {
        response.set(res);
    }

    public void clear() {
        session.remove();
        response.remove();
    }

    // ---------------------------------------------------------------- request builders

    public RequestSpecification requestSetup() {
        return requestSetup(new HashMap<>());
    }

    public RequestSpecification requestSetup(Map<String, Object> headers) {
        return baseSpec(headers, true);
    }

    /** JSON request with a raw body; an empty body sends none. */
    public RequestSpecification requestSetup(Map<String, Object> headers, String rawReqPayload) {
        return (rawReqPayload != null && !rawReqPayload.isEmpty())
                ? requestSetup(headers).body(rawReqPayload)
                : requestSetup(headers);
    }

    /** Form-encoded request. */
    public RequestSpecification requestSetup(Map<String, Object> headers, Map<String, Object> formParams) {
        return formParams.isEmpty() ? requestSetup(headers) : requestSetup(headers).formParams(formParams);
    }

    /**
     * Like {@link #requestSetup(Map)} but suppresses 2xx response-body logging — for endpoints whose
     * success body carries credentials (tokens, keys). Error bodies are still logged (masked).
     */
    public RequestSpecification requestSetupNoBodyLog(Map<String, Object> headers) {
        return baseSpec(headers, false);
    }

    /** No Content-Type at all — for the "missing Content-Type" header case (expect 415/400). */
    public RequestSpecification requestSetupNoContentType(Map<String, Object> headers, String rawReqPayload) {
        rejectContentTypeHeader(headers);
        RequestSpecification spec = RestAssured.given().filter(new RequestAssuredFilter(true));
        if (!headers.isEmpty()) {
            spec = spec.headers(headers);
        }
        if (rawReqPayload != null && !rawReqPayload.isEmpty()) {
            spec = spec.body(rawReqPayload);
        }
        return spec;
    }

    /** Sends the body verbatim under an exact (possibly non-JSON) Content-Type, no charset appended. */
    public RequestSpecification requestSetupWithContentType(Map<String, Object> headers, String rawReqPayload,
                                                            String overrideContentType) {
        rejectContentTypeHeader(headers);
        RequestSpecification spec = RestAssured.given()
                .filter(new RequestAssuredFilter(true))
                .config(RestAssured.config().encoderConfig(EncoderConfig.encoderConfig()
                        .encodeContentTypeAs(overrideContentType, ContentType.TEXT)
                        .appendDefaultContentCharsetToContentTypeIfUndefined(false)))
                .contentType(overrideContentType);
        if (!headers.isEmpty()) {
            spec = spec.headers(headers);
        }
        if (rawReqPayload != null && !rawReqPayload.isEmpty()) {
            spec = spec.body(rawReqPayload);
        }
        return spec;
    }

    private RequestSpecification baseSpec(Map<String, Object> headers, boolean logResponseBody) {
        RequestSpecification spec = RestAssured.given()
                .filter(new RequestAssuredFilter(logResponseBody))
                .contentType(contentType);
        return headers.isEmpty() ? spec : spec.headers(headers);
    }

    private static void rejectContentTypeHeader(Map<String, Object> headers) {
        for (String key : headers.keySet()) {
            if ("Content-Type".equalsIgnoreCase(key)) {
                throw new IllegalArgumentException("Pass Content-Type via the dedicated parameter, not the headers map.");
            }
        }
    }
}
