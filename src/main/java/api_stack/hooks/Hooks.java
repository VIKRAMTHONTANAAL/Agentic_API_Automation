package api_stack.hooks;

import io.cucumber.java.After;
import io.cucumber.java.Scenario;
import utils.LogHelper;
import utils.TestContext;

/**
 * Scenario-level hooks shared by every service under api_stack.
 * (Process-level setup — loading filePath.properties — lives in {@code hooks.Hooks}.)
 */
public class Hooks {

    private final TestContext context;

    public Hooks(TestContext context) {
        this.context = context;
    }

    @After
    public void tearDown(Scenario scenario) {
        if (scenario.isFailed() && context.getResponse() != null) {
            LogHelper.saveCustomLogs("Last response status", String.valueOf(context.getResponse().statusCode()));
        }
        context.clear();
    }
}
