"""
Azure Service Bus Sink Connector feature tests.

Notes
-----
Topic configuration took hints from
<https://developer.confluent.io/courses/kafka-python/adminclient-class-hands-on/>.
"""

import datetime
import logging
import os
import socket
import time

import requests
import testinfra
from azure.servicebus import ServiceBusClient
from confluent_kafka import KafkaException, Producer
from confluent_kafka.admin import AdminClient, NewTopic
from pytest_bdd import given, parsers, scenarios, then, when

scenarios('./features')
logging.basicConfig()
logger = logging.getLogger(os.path.basename(__file__))
logger.setLevel(logging.INFO)


def topic_exists(admin: AdminClient, topic: str) -> bool:
    metadata = admin.list_topics()

    for t in iter(metadata.topics.values()):
        if t.topic == topic:
            return True

    return False


def wait_for_endpoint(endpoint: str, timeout: int = 60) -> None:
    """
    Wait for an endpoint to return a 2XX status.

    Raises
    ------

    """
    now = datetime.datetime.now()
    timeout_time = now + datetime.timedelta(seconds=timeout)

    while True:
        now = datetime.datetime.now()

        if now >= timeout_time:
            raise TimeoutError(f'Timed out ({timeout}s) waiting for <{endpoint}> to become ready.')

        try:
            r = requests.get(endpoint, timeout=1)
            code = r.status_code

            if code and code >= 200 and code <= 299:
                break
        except (requests.exceptions.ConnectTimeout):
            logger.warning(f'Waiting for "{endpoint}" to return a 2XX code.')
            time.sleep(5)

@given('the Service Bus Emulator namespace', target_fixture='sbns_connection_string')
def _():
    """the Service Bus Emulator namespace."""
    connection_details = [
        'Endpoint=sb://localhost',
        'SharedAccessKeyName=RootManageSharedAccessKey',
        'SharedAccessKey=SAS_KEY_VALUE',
        'UseDevelopmentEmulator=true'
    ]
    return ';'.join(connection_details)


@when('the KC Init container is started')
def _():
    """the KC Init container is started."""
    host = testinfra.get_host('local://')
    cmd = host.run('docker compose up -d kccinit --wait')
    assert cmd.rc == 0
    wait_for_endpoint('http://localhost:8083/connectors/AzureServiceBusSink/status')


@when('the Kafka Connect container is started')
def _():
    """the Kafka Connect container is started."""
    host = testinfra.get_host('local://')
    cmd = host.run('docker compose up -d connect --wait')
    assert cmd.rc == 0


@when('the Service Bus Emulator namespace is ready')
def _():
    """the Service Buse Emulator namespace is ready."""
    endpoint = 'http://localhost:5300/health'
    wait_for_endpoint(endpoint)


@then('create the Kafka topics', target_fixture='kafka_config')
def _():
    """create the Kafka topics."""
    kafka_config = { 'bootstrap.servers': 'localhost:9092' }
    topics = [
        {
            'topic': 'vault.infra.external.kafka_connect.default.config',
            'partitions': -1,
            'config': {
                'cleanup.policy': 'compact'
            }
        },
        {
            'topic': 'vault.infra.external.kafka_connect.default.offset',
            'partitions': 25,
            'config': {
                'cleanup.policy': 'compact'
            }
        },
        {
            'topic': 'vault.infra.external.kafka_connect.default.status',
            'partitions': 5,
            'config': {
                'cleanup.policy': 'compact'
            }
        },
        {
            'topic': 'vault.api.v1.accounts.account.created',
            'partitions': -1
        },
        {
            'topic': 'vault.api.v1.audit_logs.audit_log.created',
            'partitions': 4,
            'config': {
                'max.message.bytes': '4096000'
            }
        }
    ]
    admin = AdminClient(kafka_config)
    new_topics = []

    for metadata in topics:
        topic = metadata['topic']
        partitions = int(metadata.pop('partitions'))
        config = metadata.get('config', None)

        if not topic_exists(admin, topic):
            logger.info(f'Creating topic {topic}...')

            if config is not None:
                new_topic = NewTopic(topic, num_partitions=partitions, config=config)
            else:
                new_topic = NewTopic(topic, num_partitions=partitions)

            new_topics.append(new_topic)

    if len(new_topics):
        result_dict = admin.create_topics(new_topics)

        for topic, future in result_dict.items():
            try:
                future.result()  # The result itself is None
                logger.info(f"Topic {topic} created")
            except (KafkaException) as e:
                logger.error(f"Failed to create topic {topic}: {e}")

    return kafka_config


@then(parsers.parse('expect to receive {expected_message_count:d} messages within {timeout:d} seconds'), target_fixture='highest_session_id')
def _(expected_message_count: int, timeout: int, sbns_connection_string: str):
    """expect to receive 1001 messages within 60 seconds."""
    actual_message_count = 0
    now = datetime.datetime.now()
    failure_time = now + datetime.timedelta(seconds=timeout)
    highest_session_id = 0

    with (
        ServiceBusClient.from_connection_string(sbns_connection_string) as client,
        client.get_subscription_receiver(
            'replicated-vault.api.v1.audit_logs.audit_log.created',
            'test',
        ) as receiver,
    ):
        while True:
            messages = receiver.receive_messages(600, max_wait_time=1.0)

            for message in messages:
                actual_message_count += 1
                session_id = int(message.session_id)
                highest_session_id = max(highest_session_id, session_id)

            logger.info(f'Received {len(messages)} messages.')
            now = datetime.datetime.now()

            if actual_message_count == expected_message_count or now >= failure_time:
                break

            time.sleep(1)

    if now >= failure_time:
        raise TimeoutError(
            f'Received {actual_message_count:,} of '
            f'{expected_message_count:,} messages within {timeout} seconds.'
        )

    assert actual_message_count == expected_message_count, (
        f'Expected {expected_message_count:,} messages, '
        f'but received {actual_message_count:,} '
        f'within {timeout} seconds.'
    )

    return highest_session_id


@then('load the Kafka messages')
def _(kafka_config: dict):
    """load the Kafka messages."""
    config = kafka_config.copy()
    config['client.id'] = socket.gethostname()
    producer = Producer(config)
    producer.produce('vault.api.v1.audit_logs.audit_log.created', 'Hello, world!')

    for i in range(1000):
        producer.produce(
            'vault.api.v1.audit_logs.audit_log.created',
            f'This is message {i}.',
            key=str(i)
        )

    producer.flush()


@then(parsers.parse('the highest session Id to be {expected_highest_session_id:d}'))
def _(expected_highest_session_id: int, highest_session_id: int):
    """the highest session Id to be 10."""
    assert highest_session_id == expected_highest_session_id
