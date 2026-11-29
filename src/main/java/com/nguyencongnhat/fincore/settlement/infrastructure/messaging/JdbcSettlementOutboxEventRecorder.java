package com.nguyencongnhat.fincore.settlement.infrastructure.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nguyencongnhat.fincore.settlement.application.port.out.SettlementOutboxEventRecorder;
import com.nguyencongnhat.fincore.settlement.domain.SettlementBatch;
import com.nguyencongnhat.fincore.shared.config.KafkaInfrastructureConfig;
import java.sql.Timestamp;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
class JdbcSettlementOutboxEventRecorder implements SettlementOutboxEventRecorder {
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    JdbcSettlementOutboxEventRecorder(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    @Override
    public void recordBatchReady(SettlementBatch batch) {
        UUID eventId = UUID.randomUUID();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("batchId", batch.id());
        payload.put("batchReference", batch.batchReference());
        payload.put("currency", batch.currency().getCurrencyCode());
        payload.put("itemCount", batch.itemCount());
        payload.put("totalAmount", batch.totalAmountMinor());
        payload.put("closedAt", batch.closedAt());
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("eventId", eventId);
        envelope.put("eventType", "SettlementBatchReady");
        envelope.put("eventVersion", 1);
        envelope.put("aggregateType", "SETTLEMENT_BATCH");
        envelope.put("aggregateId", batch.id());
        envelope.put("occurredAt", batch.closedAt());
        envelope.put("correlationId", batch.id());
        envelope.put("causationId", null);
        envelope.put("payload", payload);
        try {
            jdbc.update(
                    """
                    insert into fincore.outbox_events
                        (id, aggregate_type, aggregate_id, event_type, payload, status, created_at,
                         topic, partition_key)
                    values (?, 'SETTLEMENT_BATCH', ?, 'SettlementBatchReady', cast(? as jsonb),
                            'PENDING', ?, ?, ?)
                    """,
                    eventId,
                    batch.id().toString(),
                    objectMapper.writeValueAsString(envelope),
                    Timestamp.from(batch.closedAt()),
                    KafkaInfrastructureConfig.SETTLEMENT_EVENTS_TOPIC,
                    batch.id().toString());
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("settlement event serialization failed", exception);
        }
    }
}
