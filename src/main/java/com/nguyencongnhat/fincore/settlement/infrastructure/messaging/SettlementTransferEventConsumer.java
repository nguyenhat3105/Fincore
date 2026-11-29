package com.nguyencongnhat.fincore.settlement.infrastructure.messaging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nguyencongnhat.fincore.settlement.application.TransferCompletedEvent;
import com.nguyencongnhat.fincore.settlement.application.port.in.IngestTransferCompletedUseCase;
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
class SettlementTransferEventConsumer {
    static final String CONSUMER_NAME = "fincore-settlement-v1";

    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;
    private final IngestTransferCompletedUseCase ingest;
    private final Clock clock;
    private final Counter processed;
    private final Counter duplicates;

    SettlementTransferEventConsumer(
            JdbcTemplate jdbc,
            ObjectMapper objectMapper,
            IngestTransferCompletedUseCase ingest,
            Clock clock,
            MeterRegistry registry) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
        this.ingest = ingest;
        this.clock = clock;
        this.processed = registry.counter("fincore.settlement.consumer.processed");
        this.duplicates = registry.counter("fincore.settlement.consumer.duplicates");
    }

    @KafkaListener(
            topics = KafkaInfrastructureConfig.TRANSFER_EVENTS_TOPIC,
            groupId = CONSUMER_NAME)
    @Transactional
    public void consume(String value) throws Exception {
        JsonNode envelope = objectMapper.readTree(value);
        if (!"TransferCompleted".equals(required(envelope, "eventType"))) return;
        if (envelope.path("eventVersion").asInt() != 1) {
            throw new IllegalArgumentException("unsupported transfer event version");
        }
        UUID eventId = UUID.fromString(required(envelope, "eventId"));
        String aggregateId = required(envelope, "aggregateId");
        Instant now = Instant.now(clock);
        int inserted =
                jdbc.update(
                        """
                        insert into fincore.event_inbox
                            (consumer_name, event_id, event_type, aggregate_id, payload,
                             status, received_at)
                        values (?, ?, 'TransferCompleted', ?, cast(? as jsonb), 'RECEIVED', ?)
                        on conflict (consumer_name, event_id) do nothing
                        """,
                        CONSUMER_NAME,
                        eventId,
                        aggregateId,
                        value,
                        Timestamp.from(now));
        if (inserted == 0) {
            duplicates.increment();
            return;
        }
        JsonNode payload = envelope.path("payload");
        boolean created =
                ingest.ingest(
                        new TransferCompletedEvent(
                                UUID.fromString(required(payload, "transferId")),
                                UUID.fromString(required(payload, "sourceWalletId")),
                                UUID.fromString(required(payload, "destinationWalletId")),
                                requiredPositiveLong(payload, "amount"),
                                required(payload, "currency"),
                                Instant.parse(required(payload, "completedAt"))));
        if (!created) duplicates.increment();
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

    private static long requiredPositiveLong(JsonNode node, String field) {
        long value = node.path(field).asLong();
        if (value <= 0) throw new IllegalArgumentException("invalid event field: " + field);
        return value;
    }
}
