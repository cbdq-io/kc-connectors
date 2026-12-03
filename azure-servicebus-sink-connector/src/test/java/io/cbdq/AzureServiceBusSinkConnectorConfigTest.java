package io.cbdq;

import org.apache.kafka.common.config.ConfigException;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AzureServiceBusSinkConnectorConfigTest {

    private Map<String, String> properties() {
        Map<String, String> props = new HashMap<>();
        props.put(
            AzureServiceBusSinkConnectorConfig.CONNECTION_STRING_CONFIG,
            "Endpoint=sb://localhost/;SharedAccessKeyName=test;SharedAccessKey=test"
        );
        return props;
    }

    @Test
    void defaultStrategyIsNone() {
        var config = new AzureServiceBusSinkConnectorConfig(properties());

        assertEquals(
            AzureServiceBusSinkConnectorConfig.SESSION_STRATEGY_NONE,
            config.getSessionStrategy()
        );
    }

    @Test
    void legacyBooleanRemainsSupported() {
        var props = properties();
        props.put("set.kafka.partition.as.session.id", "true");

        var config = new AzureServiceBusSinkConnectorConfig(props);

        assertEquals(
            AzureServiceBusSinkConnectorConfig.SESSION_STRATEGY_PARTITION_KEY,
            config.getSessionStrategy()
        );
    }

    @Test
    void keyHashRequiresSessionCount() {
        var props = properties();
        props.put(AzureServiceBusSinkConnectorConfig.AZURE_SERVICEBUS_SESSION_STRATEGY_CONFIG, AzureServiceBusSinkConnectorConfig.SESSION_STRATEGY_KEY_HASH);

        assertThrows(
            ConfigException.class,
            () -> new AzureServiceBusSinkConnectorConfig(props)
        );
    }

    @Test
    void keyHashRejectsZeroSessionCount() {
        var props = properties();
        props.put(AzureServiceBusSinkConnectorConfig.AZURE_SERVICEBUS_SESSION_STRATEGY_CONFIG, AzureServiceBusSinkConnectorConfig.SESSION_STRATEGY_KEY_HASH);
        props.put(AzureServiceBusSinkConnectorConfig.AZURE_SERVICEBUS_SESSION_COUNT_CONFIG, "0");

        assertThrows(
            ConfigException.class,
            () -> new AzureServiceBusSinkConnectorConfig(props)
        );
    }

    @Test
    void keyHashAcceptsPositiveSessionCount() {
        var props = properties();
        props.put(AzureServiceBusSinkConnectorConfig.AZURE_SERVICEBUS_SESSION_STRATEGY_CONFIG, AzureServiceBusSinkConnectorConfig.SESSION_STRATEGY_KEY_HASH);
        props.put(AzureServiceBusSinkConnectorConfig.AZURE_SERVICEBUS_SESSION_COUNT_CONFIG, "16");

        var config = new AzureServiceBusSinkConnectorConfig(props);

        assertEquals(
            AzureServiceBusSinkConnectorConfig.SESSION_STRATEGY_KEY_HASH,
            config.getSessionStrategy()
        );

        assertEquals(
            16,
            config.getInt(
                AzureServiceBusSinkConnectorConfig.AZURE_SERVICEBUS_SESSION_COUNT_CONFIG
            )
        );
    }

    @Test
    void rejectsLegacyAndNewStrategyTogether() {
        var props = properties();
        props.put("set.kafka.partition.as.session.id", "true");
        props.put(AzureServiceBusSinkConnectorConfig.AZURE_SERVICEBUS_SESSION_STRATEGY_CONFIG, AzureServiceBusSinkConnectorConfig.SESSION_STRATEGY_KEY_HASH);
        props.put(AzureServiceBusSinkConnectorConfig.AZURE_SERVICEBUS_SESSION_COUNT_CONFIG, "16");

        assertThrows(
            ConfigException.class,
            () -> new AzureServiceBusSinkConnectorConfig(props)
        );
    }
}
