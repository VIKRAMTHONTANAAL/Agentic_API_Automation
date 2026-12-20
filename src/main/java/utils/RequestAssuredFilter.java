package utils;

import io.restassured.filter.Filter;
import io.restassured.filter.FilterContext;
import io.restassured.response.Response;
import io.restassured.specification.FilterableRequestSpecification;
import io.restassured.specification.FilterableResponseSpecification;
import org.apache.log4j.LogManager;
import org.apache.log4j.Logger;

import java.util.regex.Pattern;

/**
 * Logs every request/response to the console and the Allure report, with secrets masked.
 *
 * <p>Only the LOGGED copy is redacted; the Response returned to the test is untouched, so
 * assertions still see real values. Extend the lists below instead of adding ad-hoc masking.
 */
public class RequestAssuredFilter implements Filter {

    private static final Logger LOG = LogManager.getLogger(RequestAssuredFilter.class);

    /** JSON body fields whose string values are secrets. */
    private static final String[] SENSITIVE_STRING_FIELDS = {
            "password", "access_token", "refresh_token", "id_token", "client_secret", "apiKey"
    };

    /** Header names whose values are secrets (matched case-insensitively). */
    private static final String[] SENSITIVE_HEADERS = {
            "Authorization", "Proxy-Authorization", "X-API-Key", "Api-Key", "X-Auth-Token", "Cookie", "Set-Cookie"
    };

    /** When false, 2xx response bodies are replaced by a placeholder (error bodies are still logged). */
    private final boolean logResponseBody;

    public RequestAssuredFilter() {
        this(true);
    }

    public RequestAssuredFilter(boolean logResponseBody) {
        this.logResponseBody = logResponseBody;
    }

    @Override
    public Response filter(FilterableRequestSpecification requestSpec,
                           FilterableResponseSpecification responseSpec,
                           FilterContext filterContext) {
        Response response = filterContext.next(requestSpec, responseSpec);

        boolean suppressBody = !logResponseBody && response.getStatusCode() / 100 == 2;
        String loggedBody = suppressBody
                ? "[response body logging suppressed for this 2xx endpoint]"
                : maskSensitive(response.getBody().asString());
        Object requestBody = requestSpec.getBody();

        String log = "-----------------------------------------------------------------------------------------\n"
                + " Request Method => " + requestSpec.getMethod() + "\n"
                + " Request URI => " + requestSpec.getURI() + "\n"
                + " Request Headers =>\n" + maskHeaders(requestSpec.getHeaders().toString()) + "\n"
                + " Request Body => " + (requestBody != null ? maskSensitive(requestBody.toString()) : "null") + "\n\n"
                + " Response Status => " + response.getStatusLine() + "\n"
                + " Response Headers =>\n" + maskHeaders(response.getHeaders().toString()) + "\n"
                + " Response Body => " + loggedBody + "\n"
                + "-----------------------------------------------------------------------------------------";
        LOG.info(log);
        LogHelper.saveLogs(log);
        return response;
    }

    /** Masks secret header values in a rendered header block ({@code Name=value} per line). */
    public static String maskHeaders(String headers) {
        if (headers == null || headers.isEmpty()) {
            return headers;
        }
        String masked = headers;
        for (String name : SENSITIVE_HEADERS) {
            masked = masked.replaceAll("(?i)" + Pattern.quote(name) + "=.*", name + "=****");
        }
        return masked;
    }

    /** Masks secret string fields in a JSON body. Public so steps can sanitise failure messages. */
    public static String maskSensitive(String body) {
        if (body == null || body.isEmpty()) {
            return body;
        }
        String masked = body;
        for (String field : SENSITIVE_STRING_FIELDS) {
            masked = masked.replaceAll("(\"" + field + "\"\\s*:\\s*)\"(?:\\\\.|[^\"\\\\])*\"", "$1\"****\"");
        }
        return masked;
    }
}
