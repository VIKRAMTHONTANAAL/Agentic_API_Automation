package test_runner;

import io.cucumber.testng.AbstractTestNGCucumberTests;
import io.cucumber.testng.CucumberOptions;

/**
 * TestNG entry point (./gradlew test). Day-to-day runs use ./gradlew apiRun, which reads
 * CUCUMBER_TAGS and threads from the environment.
 */
@CucumberOptions(
        features = "src/test/resources/api_stack/features",
        glue = {"hooks", "api_stack/hooks", "api_stack/step_definitions"},
        plugin = {"pretty", "io.qameta.allure.cucumber7jvm.AllureCucumber7Jvm"},
        monochrome = true,
        tags = "@regression and not @wip and not @not-automated",
        snippets = CucumberOptions.SnippetType.CAMELCASE
)
public class TestRunner extends AbstractTestNGCucumberTests {
}
