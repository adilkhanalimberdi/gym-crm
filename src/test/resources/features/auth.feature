@auth @nfr
Feature: Authentication and Access Control in Gym CRM

  Scenario: Successful login after trainee registration
    Given a newly registered trainee "Alice" "Walker"
    When the trainee logs in with valid credentials
    Then the HTTP response status should be 200

  Scenario: Login rejected with wrong password
    Given a newly registered trainee "Bob" "Stone"
    When the trainee logs in with password "wrong-password"
    Then the HTTP response status should be 401

  Scenario: Unauthenticated access to protected trainee profile is rejected
    Given a newly registered trainee "Clara" "Hall"
    When an unauthenticated client requests the trainee profile
    Then the HTTP response status should be 401

  Scenario: Password change invalidates old password and enables new password
    Given a newly registered trainee "David" "King"
    When the trainee changes password to "NewSecure123"
    Then the HTTP response status should be 200
    When the trainee logs in with valid credentials
    Then the HTTP response status should be 401
    When the trainee logs in with password "NewSecure123"
    Then the HTTP response status should be 200
