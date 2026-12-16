@sample_users @positive @PROJ-101
Feature: 01 - Sample Users - Positive
  Happy-path coverage for GET /users, GET /users/{id}, GET /posts?userId= and the post
  write endpoints (POST/PUT/PATCH/DELETE /posts). The sample API is public (no auth), so
  the authorization and authentication dimensions are N/A (plan §8).
  Case IDs trace to docs/test-plans/sample-users/sample-users-test-plan.md.

  # §4.1
  @regression @sample_ready @p1 @USR-POS-001
  Scenario: The users list is returned
    When I request the users list from the sample API
    Then the sample API response status should be 200
    And the sample API response should be JSON
    And the sample API users list should contain 10 users

  # §4.1 — boundaries of the seeded id range
  @regression @sample_ready @p1 @USR-POS-002
  Scenario Outline: Each seeded user can be fetched by id
    When I request user "<id>" from the sample API
    Then the sample API response status should be 200
    And I should see the id field equal to <id> in the response
    And the response should contain a non-empty email field

    Examples:
      | id |
      | 1  |
      | 5  |
      | 10 |

  # §4.1
  @regression @sample_ready @p2 @USR-POS-003
  Scenario: Filtering posts by userId returns only that user's posts
    When I request the posts of user "3" from the sample API
    Then the sample API response status should be 200
    And every post returned by the sample API should belong to user 3

  # §4.2 — PROJ-102
  @regression @sample_ready @p1 @USR-POS-004 @PROJ-102
  Scenario: A valid post is created and echoed back
    When I create a post on the sample API with title "demo title", body "demo body" and userId 1
    Then the sample API response status should be 201
    And the sample API created post should echo the request and have id 101

  @regression @sample_ready @p2 @USR-POS-005 @PROJ-102
  Scenario: Replacing a post returns the new representation
    When I replace post 1 on the sample API with title "replaced title", body "replaced body" and userId 1
    Then the sample API response status should be 200
    And the sample API post title should be the requested title

  @regression @sample_ready @p2 @USR-POS-006 @PROJ-102
  Scenario: Patching a post's title changes the title
    When I change the title of post 1 on the sample API to "patched title"
    Then the sample API response status should be 200
    And I should see the title field to be "patched title" in the response

  @regression @sample_ready @p2 @USR-POS-007 @PROJ-102
  Scenario: Deleting a post returns 200 with an empty object
    When I delete post 1 on the sample API
    Then the sample API response status should be 200
    And the sample API response body should be an empty object
