@workload @security
Feature: Trainer Workload REST API Component Tests

  Scenario: Unauthenticated request is rejected with 401
    Given no authorization header
    When I query full workload for trainer "Anna.Lee"
    Then the response status should be 401

  Scenario: Tampered JWT token is rejected with 401
    Given an invalid service JWT token
    When I post a "ADD" workload for trainer "Anna.Lee" named "Anna" "Lee" on "2026-06-10" with duration 60
    Then the response status should be 401

  Scenario: Valid ADD and DELETE workload requests update monthly summary accurately
    Given a valid service JWT token
    When I post a "ADD" workload for trainer "Anna.Lee" named "Anna" "Lee" on "2026-06-10" with duration 60
    Then the response status should be 200
    When I post a "ADD" workload for trainer "Anna.Lee" named "Anna" "Lee" on "2026-06-15" with duration 45
    Then the response status should be 200
    When I query monthly summary for trainer "Anna.Lee" year 2026 month 6
    Then the response status should be 200
    And the monthly summary duration should be 105
    When I post a "DELETE" workload for trainer "Anna.Lee" named "Anna" "Lee" on "2026-06-15" with duration 30
    Then the response status should be 200
    When I query monthly summary for trainer "Anna.Lee" year 2026 month 6
    Then the response status should be 200
    And the monthly summary duration should be 75

  Scenario: Negative and edge cases return 400 and 404 without 500 errors
    Given a valid service JWT token
    When I post a "ADD" workload for trainer "" named "Anna" "Lee" on "2026-06-10" with duration -10
    Then the response status should be 400
    When I query full workload for trainer "Ghost.Trainer"
    Then the response status should be 404
    When I query monthly summary for trainer "Anna.Lee" year 2026 month 13
    Then the response status should be 400
