package com.nguyencongnhat.fincore.payout.infrastructure.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nguyencongnhat.fincore.payout.application.port.out.PayoutOutboxRecorder;
import com.nguyencongnhat.fincore.payout.domain.PayoutInstruction;
import com.nguyencongnhat.fincore.shared.config.KafkaInfrastructureConfig;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
class JdbcPayoutOutboxRecorder implements PayoutOutboxRecorder {
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    JdbcPayoutOutboxRecorder(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    @Override
    public void recordSucceeded(PayoutInstruction payout, String reference, Instant now) {
        record(
                payout,
                "PayoutSucceeded",
                Map.of(
                        "payoutId",
                        payout.id(),
                        "settlementBatchId",
                        payout.settlementBatchId(),
                        "amount",
                        payout.amountMinor(),
                        "currency",
                        payout.currency().getCurrencyCode(),
                        "provider",
                        payout.provider(),
                        "providerReference",
                        reference,
                        "processedAt",
                        now),
                now);
    }

    @Override
    public void recordFailed(PayoutInstruction payout, String code, Instant now) {
        record(
                payout,
                "PayoutFailed",
                Map.of(
                        "payoutId",
                        payout.id(),
                        "settlementBatchId",
                        payout.settlementBatchId(),
                        "failureCode",
                        code,
                        "attemptCount",
                        payout.attemptCount(),
                        "failedAt",
                        now),
                now);
    }

    private void record(
            PayoutInstruction payout, String type, Map<String, Object> payload, Instant now) {
        UUID eventId = UUID.randomUUID();
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("eventId", eventId);
        envelope.put("eventType", type);
        envelope.put("eventVersion", 1);
        envelope.put("aggregateType", "PAYOUT");
        envelope.put("aggregateId", payout.id());
        envelope.put("occurredAt", now);
        envelope.put("correlationId", payout.settlementBatchId());
        envelope.put("causationId", null);
        envelope.put("payload", payload);
        try {
            jdbc.update(
                    """
                    insert into fincore.outbox_events
                        (id, aggregate_type, aggregate_id, event_type, payload, status, created_at, topic, partition_key)
                    values (?, 'PAYOUT', ?, ?, cast(? as jsonb), 'PENDING', ?, ?, ?)
                    """,
                    eventId,
                    payout.id().toString(),
                    type,
                    objectMapper.writeValueAsString(envelope),
                    Timestamp.from(now),
                    KafkaInfrastructureConfig.PAYOUT_EVENTS_TOPIC,
                    payout.settlementBatchId().toString());
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("payout event serialization failed", exception);
        }
    }
}
