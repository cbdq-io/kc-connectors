# A Basic Sink Connector for Azure Service Bus

See <https://docs.confluent.io/platform/current/installation/configuration/connect/sink-connect-configs.html>
for the list of default configuration properties for sink connectors.

Please note the following:

- This connector only sinks to ASB topics, there is no functionality for queues.

## Custom Connector Properties

- `azure.servicebus.connection.string`: The connection string for the Azure
  Service Bus instance to connect and authenticate with.
- `retry.max.attempts`: The maximum number of attempts to connect to the ASB
  instance. Default is 3.
- `retry.wait.time.ms`: The time (in milliseconds) to wait between retries to
  connect to the ASB instance. Default is 1000.
- `topic.rename.format`: A format string for the topic name in the destination
  cluster, which may contain `${topic}` as a placeholder for the originating
  topic name. For example, `gb_${topic}` for the topic widgets will map to the
  destination topic name `gb_widgets`. Default is `"${topic}"`.

## Azure Service Bus session configuration

The `azure.servicebus.session.strategy` configuration property determines how Azure Service Bus SessionIds are assigned to messages produced by the connector.

| Property | Type | Default |
|---|---|---|
| `azure.servicebus.session.strategy` | String | `none` |

The supported strategies are:

| Strategy | Description |
|---|---|
| `none` | No Azure Service Bus SessionId is assigned to the message. |
| `partition_key` | The Kafka partition number is used as the Azure Service Bus SessionId. Messages originating from the same Kafka partition are assigned to the same Azure Service Bus session. |

### Deprecated configuration

The Boolean configuration property `set.kafka.partition.as.session.id` is deprecated and will be removed in a future release.

For backwards compatibility, the connector continues to support this property. Existing configurations should be migrated as follows:

| Deprecated configuration | Replacement configuration |
|---|---|
| `set.kafka.partition.as.session.id=false` | `azure.servicebus.session.strategy=none` |
| `set.kafka.partition.as.session.id=true` | `azure.servicebus.session.strategy=partition_key` |

If both configuration properties are explicitly supplied, `azure.servicebus.session.strategy` takes precedence.

A deprecation warning is logged whenever `set.kafka.partition.as.session.id` is explicitly supplied, regardless of its value.
