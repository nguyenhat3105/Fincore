package com.nguyencongnhat.fincore.webhook.infrastructure.messaging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nguyencongnhat.fincore.shared.config.KafkaInfrastructureConfig;
import com.nguyencongnhat.fincore.webhook.application.WebhookService;
import com.nguyencongnhat.fincore.webhook.application.port.out.WebhookRepository;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
class WebhookEventRouter {
    static final String CONSUMER_NAME = "fincore-webhook-router-v1";
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;
    private final WebhookRepository repository;
    private final Clock clock;

    WebhookEventRouter(
            JdbcTemplate jdbc,
            ObjectMapper objectMapper,
            WebhookRepository repository,
            Clock clock) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
        this.repository = repository;
        this.clock = clock;
    }

    @KafkaListener(
            topics = {
                KafkaInfrastructureConfig.TRANSFER_EVENTS_TOPIC,
                KafkaInfrastructureConfig.SETTLEMENT_EVENTS_TOPIC,
                KafkaInfrastructureConfig.PAYOUT_EVENTS_TOPIC,
                KafkaInfrastructureConfig.RECONCILIATION_EVENTS_TOPIC
            },
            groupId = CONSUMER_NAME)
    @Transactional
    public void consume(String value) throws Exception {
        JsonNode envelope = objectMapper.readTree(value);
        String type = required(envelope, "eventType");
        if (!WebhookService.SUPPORTED_EVENTS.contains(type)) return;
        if (envelope.path("eventVersion").asInt() != 1)
            throw new IllegalArgumentException("unsupported webhook event version");
        UUID eventId = UUID.fromString(required(envelope, "eventId"));
        String aggregateId = required(envelope, "aggregateId");
        Instant now = Instant.now(clock);
        int inserted =
                jdbc.update(
                        """
                insert into fincore.event_inbox
                    (consumer_name, event_id, event_type, aggregate_id, payload, status, received_at)
                values (?, ?, ?, ?, cast(? as jsonb), 'RECEIVED', ?)
                on conflict (consumer_name, event_id) do nothing
                """,
                        CONSUMER_NAME,
                        eventId,
                        type,
                        aggregateId,
                        value,
                        Timestamp.from(now));
        if (inserted == 0) return;
        repository.routeEvent(eventId, type, value, now);
        jdbc.update(
                "update fincore.event_inbox set status = 'PROCESSED', processed_at = ? where consumer_name = ? and event_id = ?",
                Timestamp.from(now),
                CONSUMER_NAME,
                eventId);
    }

    private static String required(JsonNode node, String field) {
        String value = node.path(field).asText();
        if (value.isBlank()) throw new IllegalArgumentException("missing event field: " + field);
        return value;
    }
}
