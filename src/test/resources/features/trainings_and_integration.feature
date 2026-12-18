@trainings @integration
Feature: Training Management and Workload Microservice Integration

  Scenario: Adding a training publishes an ADD workload event via JMS
    Given a newly registered trainee "Eva" "Green"
    And a newly registered trainer "Liam" "Cross" with specialization 1
    When the trainee adds a training "Morning Conditioning" on "2026-08-10" with duration 60
    Then the HTTP response status should be 200
    And a JMS "ADD" workload event with duration 60 should be published for the trainer

  Scenario: Deleting a trainee publishes DELETE workload events for cascaded trainings
    Given a newly registered trainee "Noah" "Reed"
    And a newly registered trainer "Mia" "Fox" with specialization 1
    When the trainee adds a training "Evening Cardio" on "2026-08-12" with duration 45
    Then the HTTP response status should be 200
    When the trainee deletes their own profile
    Then the HTTP response status should be 200
    And a JMS "DELETE" workload event with duration 45 should be published for the trainer

  @nfr
  Scenario: Unrelated user cannot add training for another trainee
    Given a newly registered trainee "Olivia" "Cole"
    And another registered trainee "Peter" "Nash"
    And a newly registered trainer "Quinn" "Ward" with specialization 1
    When the other trainee attempts to add a training "Unauthorized Session" for the first trainee
    Then the HTTP response status should be 403
    And no JMS workload event should be published

  Scenario: Edge case - negative training duration is rejected with 400
    Given a newly registered trainee "Ryan" "Bell"
    And a newly registered trainer "Sara" "Diaz" with specialization 1
    When the trainee adds a training "Invalid Duration" on "2026-08-15" with duration -30
    Then the HTTP response status should be 400
    And no JMS workload event should be published
