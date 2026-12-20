package api_stack.step_definitions.users;

import api_stack.helpers.users.UsersHelper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.hamcrest.MatcherAssert;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import io.restassured.module.jsv.JsonSchemaValidator;
import io.restassured.response.Response;
import org.testng.Assert;
import utils.TestContext;

import java.io.File;
import java.util.List;
import java.util.Map;

/**
 * Step definitions for the sample "users" service.
 *
 * <p>The step namespace is GLOBAL across api_stack/step_definitions/**, so every regex here is
 * namespaced with "the sample API" to avoid DuplicateStepDefinition errors when more services
 * are added.
 */
public class UsersSteps {

    private static final String SCHEMA_DIR = "src/test/resources/api_stack/schemas/";

    private final TestContext context;
    private final UsersHelper users;

    public UsersSteps(TestContext context) {
        this.context = context;
        this.users = new UsersHelper(context);
    }

    // ---------------------------------------------------------------- Given

    @Given("the sample API is reachable")
    public void theSampleApiIsReachable() {
        Response res = users.getUsers();
        Assert.assertEquals(res.statusCode(), 200, "Sample API health check failed");
    }

    // ---------------------------------------------------------------- When

    @When("I request the users list from the sample API")
    public void iRequestTheUsersList() {
        users.getUsers();
    }

    @When("I request user {string} from the sample API")
    public void iRequestUser(String id) {
        users.getUserById(id);
    }

    @When("I request the posts of user {string} from the sample API")
    public void iRequestPostsOfUser(String userId) {
        users.getPostsByUser(userId);
    }

    @When("I create a post on the sample API with title {string}, body {string} and userId {int}")
    public void iCreatePost(String title, String body, int userId) {
        context.setSession("expected_title", title);
        context.setSession("expected_body", body);
        context.setSession("expected_userId", userId);
        users.createPost(title, body, userId);
    }

    @When("I send a raw create-post body {string} to the sample API")
    public void iSendRawCreatePostBody(String rawBody) {
        users.createPostRaw(rawBody);
    }

    @When("I create a post on the sample API with {string} set to {string}")
    public void iCreatePostWithFieldState(String field, String state) {
        users.createPostWithField(field, state);
    }

    @When("I send a create-post request to the sample API with Content-Type {string} and body {string}")
    public void iSendCreatePostWithContentType(String contentType, String rawBody) {
        users.execute("create_post", null, "application/json",
                "NONE".equals(contentType) ? null : contentType, rawBody);
    }

    @When("I replace post {int} on the sample API with title {string}, body {string} and userId {int}")
    public void iReplacePost(int id, String title, String body, int userId) {
        context.setSession("expected_title", title);
        users.updatePost(id, title, body, userId);
    }

    @When("I change the title of post {int} on the sample API to {string}")
    public void iPatchPostTitle(int id, String title) {
        context.setSession("expected_title", title);
        users.patchPostTitle(id, title);
    }

    @When("I delete post {int} on the sample API")
    public void iDeletePost(int id) {
        users.deletePost(id);
    }

    // ---------------------------------------------------------------- Then

    @Then("the sample API response status should be {int}")
    public void theResponseStatusShouldBe(int expected) {
        Response res = context.getResponseOrFail();
        Assert.assertEquals(res.statusCode(), expected, "Unexpected status. Body: " + res.asString());
    }

    @Then("the sample API response should be JSON")
    public void theResponseShouldBeJson() {
        String contentType = context.getResponseOrFail().getContentType();
        Assert.assertTrue(contentType != null && contentType.startsWith("application/json"),
                "Expected application/json, got: " + contentType);
    }

    @Then("the sample API users list should contain {int} users")
    public void theUsersListShouldContain(int count) {
        List<Object> list = context.getResponseOrFail().jsonPath().getList("$");
        Assert.assertEquals(list.size(), count);
    }

    @Then("every user in the sample API list should match the user schema")
    public void everyUserMatchesSchema() {
        List<Map<String, Object>> list = context.getResponseOrFail().jsonPath().getList("$");
        Assert.assertFalse(list.isEmpty(), "Users list is empty");
        File schema = new File(SCHEMA_DIR + "user.schema.json");
        ObjectMapper mapper = new ObjectMapper();
        for (Map<String, Object> user : list) {
            MatcherAssert.assertThat("User " + user.get("id") + " violates the schema",
                    mapper.valueToTree(user).toString(), JsonSchemaValidator.matchesJsonSchema(schema));
        }
    }

    @Then("the sample API user should match the user schema")
    public void theUserMatchesSchema() {
        context.getResponseOrFail().then()
                .body(JsonSchemaValidator.matchesJsonSchema(new File(SCHEMA_DIR + "user.schema.json")));
    }

    @Then("the sample API user id should be {int}")
    public void theUserIdShouldBe(int id) {
        Assert.assertEquals(context.getResponseOrFail().jsonPath().getInt("id"), id);
    }

    @Then("the sample API response body should be an empty object")
    public void theBodyShouldBeEmptyObject() {
        Map<String, Object> body = context.getResponseOrFail().jsonPath().getMap("$");
        Assert.assertTrue(body.isEmpty(), "Expected {} but got: " + context.getResponseOrFail().asString());
    }

    @Then("every post returned by the sample API should belong to user {int}")
    public void everyPostBelongsTo(int userId) {
        List<Integer> ids = context.getResponseOrFail().jsonPath().getList("userId", Integer.class);
        Assert.assertFalse(ids.isEmpty(), "No posts returned");
        ids.forEach(id -> Assert.assertEquals(id.intValue(), userId, "Post from another user leaked into the filter"));
    }

    @Then("the sample API created post should echo the request and have id {int}")
    public void theCreatedPostEchoes(int expectedId) {
        Response res = context.getResponseOrFail();
        Assert.assertEquals(res.jsonPath().getString("title"), context.getSession().get("expected_title"));
        Assert.assertEquals(res.jsonPath().getString("body"), context.getSession().get("expected_body"));
        Assert.assertEquals(res.jsonPath().getInt("userId"), ((Integer) context.getSession().get("expected_userId")).intValue());
        Assert.assertEquals(res.jsonPath().getInt("id"), expectedId);
    }

    @Then("the sample API post title should be the requested title")
    public void thePostTitleShouldBeRequested() {
        Assert.assertEquals(context.getResponseOrFail().jsonPath().getString("title"),
                context.getSession().get("expected_title"));
    }
}
