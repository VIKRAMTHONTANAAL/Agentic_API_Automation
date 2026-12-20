@sample_users @http_headers @PROJ-102
Feature: 05 - Sample Users - HTTP headers
  Content-Type handling on POST /posts. The contract (DESIGN-1) expects 415 for a
  missing or non-JSON Content-Type; the sample backend's behaviour is unconfirmed,
  so the expected code is parameterised and held out of the nightly (plan §4.3, OQ-2).

  # ASSUMPTION: §4.3 — expected codes taken from the contract, not from observed behaviour.
  @wip @pending_dev_confirm @p2 @USR-HDR-001
  Scenario Outline: A missing or unsupported Content-Type is rejected
    When I send a create-post request to the sample API with Content-Type "<contentType>" and body "{\"title\":\"x\",\"body\":\"y\",\"userId\":1}"
    Then the sample API response status should be <expected>

    Examples:
      | contentType              | expected |
      | NONE                     | 415      |
      | text/plain               | 415      |
      | application/octet-stream | 415      |
