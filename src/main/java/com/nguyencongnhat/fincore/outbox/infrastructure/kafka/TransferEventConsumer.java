package com.nguyencongnhat.fincore.outbox.infrastructure.kafka;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nguyencongnhat.fincore.shared.config.KafkaInfrastructureConfig;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@ConditionalOnProperty(
        prefix = "fincore.outbox",
        name = "consumer-enabled",
        havingValue = "true",
        matchIfMissing = true)
class TransferEventConsumer {
    static final String CONSUMER_NAME = "fincore-transfer-projection-v1";

    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final Counter processed;
    private final Counter duplicates;

    TransferEventConsumer(
            JdbcTemplate jdbc, ObjectMapper objectMapper, Clock clock, MeterRegistry registry) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
        this.clock = clock;
        this.processed = registry.counter("fincore.inbox.processed");
        this.duplicates = registry.counter("fincore.inbox.duplicate");
    }

    @KafkaListener(
            topics = KafkaInfrastructureConfig.TRANSFER_EVENTS_TOPIC,
            groupId = CONSUMER_NAME)
    @Transactional
    public void consume(String value) throws Exception {
        JsonNode envelope = objectMapper.readTree(value);
        UUID eventId = UUID.fromString(required(envelope, "eventId"));
        String eventType = required(envelope, "eventType");
        String aggregateId = required(envelope, "aggregateId");
        if (envelope.path("eventVersion").asInt() != 1) {
            throw new IllegalArgumentException("unsupported event version");
        }
        Instant now = Instant.now(clock);
        int inserted =
                jdbc.update(
                        """
                        insert into fincore.event_inbox
                            (consumer_name, event_id, event_type, aggregate_id, payload,
                             status, received_at)
                        values (?, ?, ?, ?, cast(? as jsonb), 'RECEIVED', ?)
                        on conflict (consumer_name, event_id) do nothing
                        """,
                        CONSUMER_NAME,
                        eventId,
                        eventType,
                        aggregateId,
                        value,
                        Timestamp.from(now));
        if (inserted == 0) {
            duplicates.increment();
            return;
        }
        jdbc.update(
                """
                update fincore.event_inbox
                set status = 'PROCESSED', processed_at = ?
                where consumer_name = ? and event_id = ?
                """,
                Timestamp.from(now),
                CONSUMER_NAME,
                eventId);
        processed.increment();
    }

    private static String required(JsonNode node, String field) {
        String value = node.path(field).asText();
        if (value.isBlank()) throw new IllegalArgumentException("missing event field: " + field);
        return value;
    }
}
