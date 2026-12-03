package io.cbdq;

import org.apache.kafka.common.utils.Utils;
import org.apache.kafka.connect.sink.SinkRecord;

import java.nio.charset.StandardCharsets;

public class AzureServiceBusSessionIdResolver {

    private final String strategy;
    private final Integer sessionCount;

    public AzureServiceBusSessionIdResolver(
        String strategy,
        Integer sessionCount
    ) {
        this.strategy = strategy;
        this.sessionCount = sessionCount;
    }

    public String resolve(SinkRecord record) {
        return switch (strategy) {
            case AzureServiceBusSinkConnectorConfig.SESSION_STRATEGY_NONE ->
                null;

            case AzureServiceBusSinkConnectorConfig.SESSION_STRATEGY_PARTITION_KEY ->
                record.kafkaPartition() == null
                    ? null
                    : record.kafkaPartition().toString();

            case AzureServiceBusSinkConnectorConfig.SESSION_STRATEGY_KEY_HASH ->
                resolveKeyHash(record);

            default -> throw new IllegalArgumentException(
                "Unsupported session strategy: " + strategy
            );
        };
    }

    private String resolveKeyHash(SinkRecord record) {
        if (record.key() == null) {
            if (record.kafkaPartition() == null) {
                throw new AzureServiceBusSinkException(
                    "Cannot determine session ID: both Kafka key and partition are null"
                );
            }

            return Integer.toString(
                Math.floorMod(record.kafkaPartition(), sessionCount)
            );
        }

        byte[] keyBytes;

        if (record.key() instanceof byte[] bytes) {
            keyBytes = bytes;
        } else if (record.key() instanceof String string) {
            keyBytes = string.getBytes(StandardCharsets.UTF_8);
        } else {
            throw new AzureServiceBusSinkException(
                "Unsupported Kafka record key type for key_hash: "
                    + record.key().getClass().getName()
            );
        }

        int hash = Utils.murmur2(keyBytes);

        return Integer.toString(
            Math.floorMod(hash, sessionCount)
        );
    }
}
