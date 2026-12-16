@sample_users @response_fields @PROJ-101
Feature: 07 - Sample Users - Response fields
  Response shape (JSON schema), not-found behaviour and persistence read-back.

  # §3.0
  @regression @sample_ready @p1 @USR-RESP-001
  Scenario: Every user in the list matches the user schema
    When I request the users list from the sample API
    Then the sample API response status should be 200
    And every user in the sample API list should match the user schema

  @regression @sample_ready @p2 @USR-RESP-002
  Scenario: A single user matches the user schema
    When I request user "1" from the sample API
    Then the sample API response status should be 200
    And the sample API user should match the user schema

  # §4.5 — ids outside the seeded range and malformed ids
  @regression @sample_ready @p1 @USR-RESP-003
  Scenario Outline: An unknown or malformed user id returns 404 with an empty object
    When I request user "<id>" from the sample API
    Then the sample API response status should be 404
    And the sample API response body should be an empty object

    Examples:
      | id    | note                 |
      | 0     | below lower boundary |
      | 11    | above upper boundary |
      | 99999 | far out of range     |
      | abc   | non-numeric          |
      | -1    | negative             |

  # §5.0 — the sample backend does not persist writes, so read-back can't be asserted here.
  @not-automated @p3 @USR-RESP-004 @PROJ-102
  Scenario: A created post can be read back
    # [Manual] Verify against a real backend: POST /posts, then GET /posts/{id} returns the same fields.
    When I create a post on the sample API with title "persist me", body "x" and userId 1
    Then the sample API response status should be 201
