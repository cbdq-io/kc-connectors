package io.cbdq;

import org.apache.kafka.common.config.AbstractConfig;
import org.apache.kafka.common.config.ConfigDef;
import org.apache.kafka.common.config.ConfigException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;

public class AzureServiceBusSinkConnectorConfig extends AbstractConfig {

    public static final String CONNECTION_STRING_CONFIG = "azure.servicebus.connection.string";
    private static final String CONNECTION_STRING_DOC = "Azure Service Bus connection string.";

    public static final String RETRY_MAX_ATTEMPTS_CONFIG = "retry.max.attempts";
    private static final String RETRY_MAX_ATTEMPTS_DOC = "Maximum number of retry attempts.";

    public static final String RETRY_DELAY_MS_CONFIG = "retry.delay.ms";
    private static final String RETRY_DELAY_MS_DOC = "Base delay between retries in milliseconds.";

    public static final String RETRY_MAX_DELAY_MS_CONFIG = "retry.max.delay.ms";
    private static final String RETRY_MAX_DELAY_MS_DOC = "Maximum delay between retry attempts in milliseconds.";

    public static final String RETRY_TOTAL_TIMEOUT_MS_CONFIG = "retry.total.timeout.ms";
    private static final String RETRY_TOTAL_TIMEOUT_MS_DOC = "Maximum total timeout for all retry attempts in milliseconds.";

    public static final String RETRY_MODE_CONFIG = "retry.mode";
    private static final String RETRY_MODE_DOC = "Retry mode: 'exponential' or 'fixed'.";

    public static final String SET_KAFKA_PARTITION_AS_SESSION_ID_CONFIG = "set.kafka.partition.as.session.id";
    private static final String SET_KAFKA_PARTITION_AS_SESSION_ID_DOC = "Set Kafka partition as session ID.  DEPRECATED: Use azure.servicebus.session.strategy instead.";

    public static final String TOPIC_RENAME_FORMAT_CONFIG = "topic.rename.format";
    private static final String TOPIC_RENAME_FORMAT_DOC = "Destination topic name format.";

    public static final String AZURE_SERVICEBUS_SESSION_STRATEGY_CONFIG = "azure.servicebus.session.strategy";
    private static final String AZURE_SERVICEBUS_SESSION_STRATEGY_DOC = "Strategy used to determine the Azure Service Bus SessionId.";
    public static final String SESSION_STRATEGY_NONE = "none";
    public static final String SESSION_STRATEGY_PARTITION_KEY = "partition_key";
    public static final String SESSION_STRATEGY_KEY_HASH = "key_hash";
    public static final String AZURE_SERVICEBUS_SESSION_COUNT_CONFIG =
        "azure.servicebus.session.count";
    private static final String AZURE_SERVICEBUS_SESSION_COUNT_DOC = "Number of downstream sessions when using the key_hash strategy.";

    private static final Logger log = LoggerFactory.getLogger(AzureServiceBusSinkConnectorConfig.class);

    public static final ConfigDef CONFIG_DEF = new ConfigDef()
        .define(CONNECTION_STRING_CONFIG, ConfigDef.Type.PASSWORD, ConfigDef.Importance.HIGH, CONNECTION_STRING_DOC)
        .define(RETRY_MAX_ATTEMPTS_CONFIG, ConfigDef.Type.INT, 3, ConfigDef.Importance.MEDIUM, RETRY_MAX_ATTEMPTS_DOC)
        .define(RETRY_DELAY_MS_CONFIG, ConfigDef.Type.INT, 800, ConfigDef.Importance.MEDIUM, RETRY_DELAY_MS_DOC)
        .define(RETRY_MAX_DELAY_MS_CONFIG, ConfigDef.Type.INT, 8000, ConfigDef.Importance.MEDIUM, RETRY_MAX_DELAY_MS_DOC)
        .define(RETRY_TOTAL_TIMEOUT_MS_CONFIG, ConfigDef.Type.INT, 60000, ConfigDef.Importance.MEDIUM, RETRY_TOTAL_TIMEOUT_MS_DOC)
        .define(RETRY_MODE_CONFIG, ConfigDef.Type.STRING, "exponential", ConfigDef.Importance.MEDIUM, RETRY_MODE_DOC)
        .define(SET_KAFKA_PARTITION_AS_SESSION_ID_CONFIG, ConfigDef.Type.BOOLEAN, false, ConfigDef.Importance.MEDIUM, SET_KAFKA_PARTITION_AS_SESSION_ID_DOC)
        .define(TOPIC_RENAME_FORMAT_CONFIG, ConfigDef.Type.STRING, "${topic}", ConfigDef.Importance.HIGH, TOPIC_RENAME_FORMAT_DOC)
        .define(
            AZURE_SERVICEBUS_SESSION_STRATEGY_CONFIG,
            ConfigDef.Type.STRING,
            SESSION_STRATEGY_NONE,
            ConfigDef.ValidString.in(
                SESSION_STRATEGY_NONE,
                SESSION_STRATEGY_PARTITION_KEY,
                SESSION_STRATEGY_KEY_HASH
            ),
            ConfigDef.Importance.MEDIUM,
            AZURE_SERVICEBUS_SESSION_STRATEGY_DOC
        )
        .define(
            AZURE_SERVICEBUS_SESSION_COUNT_CONFIG,
            ConfigDef.Type.INT,
            null,
            ConfigDef.Importance.MEDIUM,
            AZURE_SERVICEBUS_SESSION_COUNT_DOC
        );

    public AzureServiceBusSinkConnectorConfig(Map<String, String> parsedConfig) {
        super(CONFIG_DEF, parsedConfig);

        boolean legacyConfigured = originals().containsKey(
            SET_KAFKA_PARTITION_AS_SESSION_ID_CONFIG
        );
        boolean strategyConfigured = originals().containsKey(
            AZURE_SERVICEBUS_SESSION_STRATEGY_CONFIG
        );

        if (legacyConfigured && strategyConfigured) {
            throw new ConfigException(
                "Cannot configure both "
                    + SET_KAFKA_PARTITION_AS_SESSION_ID_CONFIG
                    + " and "
                    + AZURE_SERVICEBUS_SESSION_STRATEGY_CONFIG
            );
        }

        if (SESSION_STRATEGY_KEY_HASH.equals(getSessionStrategy())) {
            Integer sessionCount = getInt(AZURE_SERVICEBUS_SESSION_COUNT_CONFIG);

            if (sessionCount == null || sessionCount <= 0) {
                throw new ConfigException(
                    AZURE_SERVICEBUS_SESSION_COUNT_CONFIG,
                    sessionCount,
                    "Must be a positive integer when using key_hash"
                );
            }
        }

        if (originals().containsKey(SET_KAFKA_PARTITION_AS_SESSION_ID_CONFIG)) {
            log.warn(
                "The configuration property '{}' is deprecated and will be removed "
                + "in a future release. Use '{}' instead.",
                SET_KAFKA_PARTITION_AS_SESSION_ID_CONFIG,
                AZURE_SERVICEBUS_SESSION_STRATEGY_CONFIG
            );
        }
    }

    public String getSessionStrategy() {
        if (originals().containsKey(AZURE_SERVICEBUS_SESSION_STRATEGY_CONFIG)) {
            return getString(AZURE_SERVICEBUS_SESSION_STRATEGY_CONFIG);
        }

        return getBoolean(SET_KAFKA_PARTITION_AS_SESSION_ID_CONFIG)
            ? SESSION_STRATEGY_PARTITION_KEY
            : SESSION_STRATEGY_NONE;
    }
}
