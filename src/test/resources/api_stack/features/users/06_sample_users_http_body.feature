@sample_users @http_body @PROJ-102
Feature: 06 - Sample Users - HTTP body
  Request-body validation on POST /posts. Required fields per the contract: title, body,
  userId. The sample backend is a fake that may accept invalid bodies, so expected codes
  are parameterised and tagged @pending_dev_confirm until confirmed (plan §4.4, OQ-1).

  # ASSUMPTION: §4.4 — validation behaviour unconfirmed; expected code parameterised.
  @wip @pending_dev_confirm @p2 @USR-BODY-001
  Scenario Outline: A missing / blank / null required post field is rejected
    When I create a post on the sample API with "<field>" set to "<state>"
    Then the sample API response status should be <expected>

    Examples:
      | field  | state   | expected |
      | title  | missing | 400      |
      | title  | blank   | 400      |
      | title  | null    | 400      |
      | body   | missing | 400      |
      | userId | missing | 400      |
      | userId | null    | 400      |

  # wip: the contract expects 400; the sample backend is believed to return 500.
  # Do not bend the assertion to match — confirm with the service owner first.
  @wip @pending_dev_confirm @p2 @USR-BODY-002
  Scenario Outline: A malformed or empty body is rejected with 400
    When I send a raw create-post body "<body>" to the sample API
    Then the sample API response status should be 400

    Examples:
      | body        | note              |
      | {title:     | truncated JSON    |
      | not json    | not JSON at all   |
