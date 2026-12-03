package io.cbdq;

import org.apache.kafka.common.utils.Utils;
import org.apache.kafka.connect.sink.SinkRecord;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class AzureServiceBusSessionIdResolverTest {

    private SinkRecord record(int partition, Object key) {
        return new SinkRecord(
            "test-topic",
            partition,
            null,
            key,
            null,
            "test-value",
            0L
        );
    }

    @Test
    void noneDoesNotSetSessionId() {
        var resolver = new AzureServiceBusSessionIdResolver(
            AzureServiceBusSinkConnectorConfig.SESSION_STRATEGY_NONE,
            null
        );

        assertNull(resolver.resolve(record(3, "test-key")));
    }

    @Test
    void partitionKeyUsesKafkaPartition() {
        var resolver = new AzureServiceBusSessionIdResolver(
            AzureServiceBusSinkConnectorConfig.SESSION_STRATEGY_PARTITION_KEY,
            null
        );

        assertEquals("3", resolver.resolve(record(3, "test-key")));
    }

    @Test
    void keyHashProducesExpectedSessionId() {
        var resolver = new AzureServiceBusSessionIdResolver(
            AzureServiceBusSinkConnectorConfig.SESSION_STRATEGY_KEY_HASH,
            16
        );

        byte[] key = "test-key".getBytes(StandardCharsets.UTF_8);
        int expected = Math.floorMod(Utils.murmur2(key), 16);

        assertEquals(
            Integer.toString(expected),
            resolver.resolve(record(0, "test-key"))
        );
    }

    @Test
    void sameKeyAlwaysProducesSameSessionAcrossPartitions() {
        var resolver = new AzureServiceBusSessionIdResolver(
            AzureServiceBusSinkConnectorConfig.SESSION_STRATEGY_KEY_HASH,
            16
        );

        assertEquals(
            resolver.resolve(record(0, "customer-123")),
            resolver.resolve(record(7, "customer-123"))
        );
    }

    @Test
    void byteArrayAndStringKeysProduceSameSessionId() {
        var resolver = new AzureServiceBusSessionIdResolver(
            AzureServiceBusSinkConnectorConfig.SESSION_STRATEGY_KEY_HASH,
            16
        );

        assertEquals(
            resolver.resolve(record(0, "customer-123")),
            resolver.resolve(
                record(0, "customer-123".getBytes(StandardCharsets.UTF_8))
            )
        );
    }

    @Test
    void nullKeyFallsBackToKafkaPartition() {
        var resolver = new AzureServiceBusSessionIdResolver(
            AzureServiceBusSinkConnectorConfig.SESSION_STRATEGY_KEY_HASH,
            16
        );

        assertEquals("3", resolver.resolve(record(3, null)));
        assertEquals("3", resolver.resolve(record(19, null)));
    }

    @Test
    void allGeneratedSessionIdsAreWithinConfiguredRange() {
        var resolver = new AzureServiceBusSessionIdResolver(
            AzureServiceBusSinkConnectorConfig.SESSION_STRATEGY_KEY_HASH,
            16
        );

        for (int i = 0; i < 1000; i++) {
            String sessionId = resolver.resolve(record(0, "key-" + i));
            int value = Integer.parseInt(sessionId);

            assertTrue(value >= 0);
            assertTrue(value < 16);
        }
    }

    @Test
    void unsupportedKeyTypesAreRejected() {
        var resolver = new AzureServiceBusSessionIdResolver(
            AzureServiceBusSinkConnectorConfig.SESSION_STRATEGY_KEY_HASH,
            16
        );

        assertThrows(
            AzureServiceBusSinkException.class,
            () -> resolver.resolve(record(0, 123))
        );
    }
}
