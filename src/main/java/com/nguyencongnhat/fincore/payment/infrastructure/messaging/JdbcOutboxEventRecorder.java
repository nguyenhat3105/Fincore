package com.nguyencongnhat.fincore.payment.infrastructure.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nguyencongnhat.fincore.payment.application.port.out.OutboxEventRecorder;
import com.nguyencongnhat.fincore.payment.domain.Transfer;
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
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("eventId", eventId);
        payload.put("transferId", transfer.id().value());
        payload.put("sourceWalletId", transfer.sourceWalletId());
        payload.put("destinationWalletId", transfer.destinationWalletId());
        payload.put("amount", transfer.amountMinor());
        payload.put("currency", transfer.currency().getCurrencyCode());
        payload.put("journalEntryId", transfer.journalEntryId());
        payload.put("completedAt", transfer.completedAt());
        try {
            jdbc.update(
                    """
                    insert into fincore.outbox_events
                        (id, aggregate_type, aggregate_id, event_type, payload, status, created_at)
                    values (?, 'TRANSFER', ?, 'TransferCompleted', cast(? as jsonb), 'PENDING', ?)
                    """,
                    eventId,
                    transfer.id().value().toString(),
                    objectMapper.writeValueAsString(payload),
                    Timestamp.from(transfer.completedAt()));
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("transfer event serialization failed", exception);
        }
    }
}
