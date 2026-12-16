package utils;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.restassured.builder.ResponseSpecBuilder;
import io.restassured.module.jsv.JsonSchemaValidator;
import io.restassured.specification.ResponseSpecification;
import static org.hamcrest.Matchers.*;
import java.util.Map;

public class ResponseSpecs {

    /**
     * Creates a generic ResponseSpecification with optional custom headers, schema validation, and body assertions.
     *
     * @param headers        A map containing header names and their expected values (optional).
     * @param schemaPath     Path to the JSON schema file (optional).
     * @param bodyAssertions A map of JSON paths and their expected values for body validation (optional).
     * @return A RestAssured ResponseSpecification with the defined expectations.
     */
    public static ResponseSpecification getGenericResponseSpec(Map<String, Object> headers, String schemaPath, Map<String, Object> bodyAssertions) {
        ResponseSpecBuilder specBuilder = new ResponseSpecBuilder()
                .expectStatusCode(both(greaterThanOrEqualTo(200)).and(lessThan(300)))
                .expectResponseTime(lessThan(100000L));

        if (headers != null && !headers.isEmpty()) {
            specBuilder.expectHeaders(headers);
        }

        if (schemaPath != null && !schemaPath.isEmpty()) {
            specBuilder.expectBody(JsonSchemaValidator.matchesJsonSchema(schemaPath));
        }

        if (bodyAssertions != null && !bodyAssertions.isEmpty()) {
            bodyAssertions.forEach((key, value) -> specBuilder.expectBody(key, equalTo(value)));
        }

        return specBuilder.build();
    }

    /**
     * Overload: Creates a generic ResponseSpecification with body assertions provided as a JSON string.
     *
     * @param bodyAssertionsJson A JSON string of body assertions.
     * @return A RestAssured ResponseSpecification with the defined expectations.
     * @throws Exception If JSON parsing fails.
     */
    public static ResponseSpecification getGenericResponseSpecFromJson(String bodyAssertionsJson) throws Exception {
        ObjectMapper objectMapper = new ObjectMapper();
        Map<String, Object> bodyAssertions = objectMapper.readValue(bodyAssertionsJson, Map.class);

        return getGenericResponseSpec(null, null, bodyAssertions);
    }

    /**
     * Overload: Creates a generic ResponseSpecification without headers, schema validation, or body assertions.
     *
     * @return A RestAssured ResponseSpecification with the defined expectations.
     */
    public static ResponseSpecification getGenericResponseSpec() {
        return getGenericResponseSpec(null, null, null);
    }

    /**
     * Overload: Creates a generic ResponseSpecification with schema validation only.
     *
     * @param schemaPath Path to the JSON schema file.
     * @return A RestAssured ResponseSpecification with the defined expectations.
     */
    public static ResponseSpecification getGenericResponseSpec(String schemaPath) {
        return getGenericResponseSpec(null, schemaPath, null);
    }

    /**
     * Overload: Creates a generic ResponseSpecification with body assertions only.
     *
     * @param bodyAssertions A map of JSON paths and their expected values for body validation.
     * @return A RestAssured ResponseSpecification with the defined expectations.
     */
    public static ResponseSpecification getGenericResponseSpec(Map<String, Object> bodyAssertions) {
        return getGenericResponseSpec(null, null, bodyAssertions);
    }
}
