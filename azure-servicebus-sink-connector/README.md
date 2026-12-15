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

The `azure.servicebus.session.strategy` configuration property determines how Azure Service Bus `SessionId` values are assigned to messages produced by the connector.

| Property | Type | Default | Description |
|---|---|---|---|
| `azure.servicebus.session.strategy` | String | `none` | Strategy used to determine the downstream Azure Service Bus `SessionId`. |
| `azure.servicebus.session.count` | Integer | None | Number of downstream sessions. Required when using the `key_hash` strategy and must be greater than zero. |

### Supported strategies

| Strategy | Description |
|---|---|
| `none` | No Azure Service Bus `SessionId` is assigned to the message. |
| `partition_key` | The Kafka partition number is used as the Azure Service Bus `SessionId`. Messages originating from the same Kafka partition are assigned to the same Azure Service Bus session. |
| `key_hash` | The Kafka record key is hashed to determine the Azure Service Bus `SessionId`, allowing more downstream sessions than Kafka topic partitions. |

### Hash-based session assignment

When using `key_hash`, the connector calculates the downstream session ID using Kafka's Murmur2 hashing algorithm:

```text
SessionId = floorMod(murmur2(recordKey), sessionCount)
```

The generated `SessionId` is a numeric string between `0` and `session.count - 1`, inclusive.

String keys are encoded using UTF-8 before hashing. Byte-array keys are hashed directly. Other key types are not supported by this strategy.

If the Kafka record key is null, the Kafka partition number is used instead:

```text
SessionId = floorMod(kafkaPartition, sessionCount)
```

This ensures messages without keys are assigned to a session within the configured range.

For example, the following configuration distributes messages across up to 16 downstream Azure Service Bus sessions, independently of the number of Kafka topic partitions:

```json
{
  "azure.servicebus.session.strategy": "key_hash",
  "azure.servicebus.session.count": 16
}
```

Messages with identical Kafka record keys will consistently be assigned to the same downstream session, provided the session count and hashing algorithm remain unchanged.

**Important considerations:**

- Increasing the number of Azure Service Bus sessions allows greater downstream processing concurrency but does not increase Kafka Connect task parallelism.
- Changing `azure.servicebus.session.count` can cause existing record keys to be assigned to different sessions, potentially affecting message ordering while messages remain in previously assigned sessions.
- Messages with different keys may be assigned to the same session because of hash collisions.
- Messages without keys are grouped according to their Kafka partition number, modulo the configured session count.

### Deprecated configuration

The Boolean configuration property `set.kafka.partition.as.session.id` is deprecated and will be removed in a future release.

For backwards compatibility, the connector continues to support this property. Existing configurations should be migrated as follows:

| Deprecated configuration | Replacement configuration |
|---|---|
| `set.kafka.partition.as.session.id=false` | `azure.servicebus.session.strategy=none` |
| `set.kafka.partition.as.session.id=true` | `azure.servicebus.session.strategy=partition_key` |

If `azure.servicebus.session.strategy` is not explicitly supplied, the existing Boolean configuration determines the strategy.

If both properties are explicitly supplied, the connector rejects the configuration to prevent ambiguity.

A deprecation warning is logged whenever `set.kafka.partition.as.session.id` is explicitly supplied, regardless of its value.
