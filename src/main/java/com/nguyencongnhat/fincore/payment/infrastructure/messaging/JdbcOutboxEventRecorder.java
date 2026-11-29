package com.nguyencongnhat.fincore.payment.infrastructure.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nguyencongnhat.fincore.payment.application.port.out.OutboxEventRecorder;
import com.nguyencongnhat.fincore.payment.domain.Transfer;
import com.nguyencongnhat.fincore.shared.config.KafkaInfrastructureConfig;
import java.sql.Timestamp;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
class JdbcOutboxEventRecorder implements OutboxEventRecorder {
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    JdbcOutboxEventRecorder(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    @Override
    public void recordTransferCompleted(Transfer transfer) {
        UUID eventId = UUID.randomUUID();
        Map<String, Object> eventPayload = new LinkedHashMap<>();
        eventPayload.put("transferId", transfer.id().value());
        eventPayload.put("sourceWalletId", transfer.sourceWalletId());
        eventPayload.put("destinationWalletId", transfer.destinationWalletId());
        eventPayload.put("amount", transfer.amountMinor());
        eventPayload.put("currency", transfer.currency().getCurrencyCode());
        eventPayload.put("journalEntryId", transfer.journalEntryId());
        eventPayload.put("completedAt", transfer.completedAt());
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("eventId", eventId);
        envelope.put("eventType", "TransferCompleted");
        envelope.put("eventVersion", 1);
        envelope.put("aggregateType", "TRANSFER");
        envelope.put("aggregateId", transfer.id().value());
        envelope.put("occurredAt", transfer.completedAt());
        envelope.put("correlationId", transfer.id().value());
        envelope.put("causationId", null);
        envelope.put("payload", eventPayload);
        try {
            jdbc.update(
                    """
                    insert into fincore.outbox_events
                        (id, aggregate_type, aggregate_id, event_type, payload, status, created_at,
                         topic, partition_key)
                    values (?, 'TRANSFER', ?, 'TransferCompleted', cast(? as jsonb), 'PENDING', ?, ?, ?)
                    """,
                    eventId,
                    transfer.id().value().toString(),
                    objectMapper.writeValueAsString(envelope),
                    Timestamp.from(transfer.completedAt()),
                    KafkaInfrastructureConfig.TRANSFER_EVENTS_TOPIC,
                    transfer.id().value().toString());
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("transfer event serialization failed", exception);
        }
    }
}
