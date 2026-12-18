@messaging @integration
Feature: Trainer Workload JMS Messaging Integration

  Scenario: Authorized JMS ADD and DELETE events update queryable workload summary
    Given a valid service JWT token
    When a JMS "ADD" workload message arrives for trainer "Mark.Taylor" named "Mark" "Taylor" on "2026-09-01" with duration 90
    And a JMS "DELETE" workload message arrives for trainer "Mark.Taylor" named "Mark" "Taylor" on "2026-09-01" with duration 30
    And I query monthly summary for trainer "Mark.Taylor" year 2026 month 9
    Then the response status should be 200
    And the monthly summary duration should be 60

  Scenario: Invalid JMS payload is routed to the dead letter queue
    Given a valid service JWT token
    When a JMS "ADD" workload message arrives for trainer "" named "Mark" "Taylor" on "2026-09-01" with duration -15
    Then the message should be routed to the dead letter queue

  @security
  Scenario: Unauthorized JMS message is routed to the dead letter queue
    Given an invalid service JWT token
    When a JMS "ADD" workload message arrives for trainer "Mark.Taylor" named "Mark" "Taylor" on "2026-09-01" with duration 60
    Then the message should be routed to the dead letter queue
