package api_stack.step_definitions.common;

import io.cucumber.java.en.Then;
import io.restassured.response.Response;
import org.testng.Assert;
import utils.TestContext;

/**
 * Service-agnostic assertion steps, defined ONCE for every service.
 *
 * <p>Reuse these verbatim from any feature; never redeclare the same regex in a service's step
 * class (Cucumber glue is global, a duplicate throws DuplicateStepDefinition at startup).
 * Status-code steps are deliberately NOT here — each service defines its own, namespaced.
 */
public class CommonSteps {

    private final TestContext context;

    public CommonSteps(TestContext context) {
        this.context = context;
    }

    @Then("^I should see the (.*) field to be \"(.*)\" in the response$")
    public void fieldShouldBeString(String jsonPath, String expected) {
        Response res = context.getResponseOrFail();
        Assert.assertEquals(res.jsonPath().getString(jsonPath), expected, "Field '" + jsonPath + "'");
    }

    @Then("^I should see the (.*) field equal to (-?\\d+) in the response$")
    public void fieldShouldEqualNumber(String jsonPath, long expected) {
        Response res = context.getResponseOrFail();
        Object actual = res.jsonPath().get(jsonPath);
        Assert.assertNotNull(actual, "Field '" + jsonPath + "' is missing");
        Assert.assertEquals(((Number) actual).longValue(), expected, "Field '" + jsonPath + "'");
    }

    @Then("^the response should contain a non-empty (.*) field$")
    public void fieldShouldBeNonEmpty(String jsonPath) {
        Response res = context.getResponseOrFail();
        Object value = res.jsonPath().get(jsonPath);
        Assert.assertNotNull(value, "Field '" + jsonPath + "' is missing");
        if (value instanceof java.util.Collection) {
            Assert.assertFalse(((java.util.Collection<?>) value).isEmpty(), "Field '" + jsonPath + "' is empty");
        } else {
            Assert.assertFalse(value.toString().isBlank(), "Field '" + jsonPath + "' is blank");
        }
    }
}
