package client;

import deserializers.Config;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import utils.ymlReader;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * Builds callable API methods from config.yml and executes them.
 *
 * <p>Each entry under {@code environments.<env>.endpoints.<group>.apis} becomes a named method
 * (e.g. {@code get_user_by_id}) bound to a host, URL template and HTTP verb. Helpers call
 * {@link #createDynamicMethod} once, then {@link #executeApiMethod} by name.
 */
public class ClientHelper implements Client {

    private static final Logger LOG = Logger.getLogger(ClientHelper.class.getName());

    @FunctionalInterface
    interface ApiMethod {
        Response execute(RequestSpecification reqSpec);
    }

    private static final Map<String, ApiMethod> apiMethod = new ConcurrentHashMap<>();
    // Verb registered per method name, so executeApiMethod can decide whether a 5xx is safe to retry.
    private static final Map<String, String> apiMethodVerb = new ConcurrentHashMap<>();

    public static final String environment = System.getenv().getOrDefault("environment", "staging");
    private static final Config.ConfigHelper config = resolveConfig();

    private static Config.ConfigHelper resolveConfig() {
        Config.ConfigHelper cfg = ymlReader.getConfig().getEnvironments().get(environment);
        if (cfg == null) {
            throw new IllegalStateException("No '" + environment + "' block under environments: in config.yml");
        }
        return cfg;
    }

    @Override
    public void createDynamicMethod(String host, String endpoint) {
        createDynamicMethod(host, endpoint, null);
    }

    /**
     * Registers every API of an endpoint group.
     *
     * @param host     key under {@code host:} in config.yml
     * @param endpoint key under {@code endpoints:} in config.yml
     * @param params   values substituted, in order, into {@code {placeholders}} in the URL
     */
    @Override
    public void createDynamicMethod(String host, String endpoint, String[] params) {
        String baseURI = config.getHost().get(host);
        if (baseURI == null) {
            throw new IllegalArgumentException("Unknown host '" + host + "' in config.yml (" + environment + ")");
        }
        Config.ApiConfig group = config.getEndpoints().get(endpoint);
        if (group == null) {
            throw new IllegalArgumentException("Unknown endpoint group '" + endpoint + "' in config.yml (" + environment + ")");
        }
        List<Config.Apis> apis = group.getApis();
        String nameSpace = group.getBase_namespace() == null ? "" : group.getBase_namespace();

        for (Config.Apis api : apis) {
            String methodName = api.getMethodName();
            String methodType = api.getMethodType() == null ? "" : api.getMethodType().toLowerCase();
            String finalUrl = getUrl(params, api, nameSpace);

            apiMethodVerb.put(methodName, methodType);
            apiMethod.put(methodName, (spec) -> {
                spec.baseUri(baseURI);
                switch (methodType) {
                    case "get":     return spec.get(finalUrl);
                    case "post":    return spec.post(finalUrl);
                    case "put":     return spec.put(finalUrl);
                    case "patch":   return spec.patch(finalUrl);
                    case "delete":  return spec.delete(finalUrl);
                    case "head":    return spec.head(finalUrl);
                    case "options": return spec.options(finalUrl);
                    default:
                        throw new IllegalArgumentException("Unknown method type '" + methodType + "' for " + methodName);
                }
            });
        }
    }

    /**
     * Executes a registered method. A transient 5xx is retried up to 5 times, but ONLY for
     * idempotent verbs: re-sending a POST/PATCH after a 5xx (e.g. a 504 returned after the
     * origin already applied the write) would double-submit and turn a real success into a
     * spurious failure.
     */
    @Override
    public Response executeApiMethod(String methodName, RequestSpecification reqSpec) {
        ApiMethod method = apiMethod.get(methodName);
        if (method == null) {
            throw new IllegalStateException("API method '" + methodName + "' is not registered. "
                    + "Call createDynamicMethod(host, endpoint) first.");
        }
        Response response = method.execute(reqSpec);

        if (isIdempotentVerb(methodName)) {
            int attempts = 0;
            while (attempts < 5 && response.statusCode() >= 500 && response.statusCode() <= 599) {
                LOG.info("Retrying " + methodName + " after " + response.statusCode() + " (attempt " + (attempts + 1) + ")");
                response = method.execute(reqSpec);
                attempts++;
            }
        }
        return response;
    }

    private static boolean isIdempotentVerb(String methodName) {
        String verb = apiMethodVerb.get(methodName);
        if (verb == null) {
            return false;
        }
        switch (verb) {
            case "get":
            case "put":
            case "delete":
            case "head":
            case "options":
                return true;
            default:
                return false;
        }
    }

    /** Prepends the namespace and replaces {placeholders} in order with params. */
    private static String getUrl(String[] params, Config.Apis api, String nameSpace) {
        String url = nameSpace.isBlank() ? api.getUrl() : nameSpace + api.getUrl();
        if (params != null) {
            int paramIndex = 0;
            while (url.contains("{") && paramIndex < params.length) {
                int start = url.indexOf("{");
                int end = url.indexOf("}", start);
                if (end < 0) {
                    break;
                }
                url = url.substring(0, start) + params[paramIndex++] + url.substring(end + 1);
            }
        }
        return url;
    }
}
