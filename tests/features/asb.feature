Feature: Azure Service Bus Sink Connector

    Scenario: Entry Requirements
        Given the Service Bus Emulator namespace
        When the Service Buse Emulator namespace is ready
        Then create the Kafka topics
        And load the Kafka messages

    Scenario: Run the Components and Check the Results
        Given the Service Bus Emulator namespace
        When the Kafka Connect container is started
        And the KC Init container is started
        Then expect to receive 1001 messages within 60 seconds
        And the highest session Id to be 3
