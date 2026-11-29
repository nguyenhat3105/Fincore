package com.nguyencongnhat.fincore.reconciliation.infrastructure.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nguyencongnhat.fincore.reconciliation.application.DiscrepancyView;
import com.nguyencongnhat.fincore.reconciliation.application.ReconciliationRunView;
import com.nguyencongnhat.fincore.reconciliation.application.port.out.ReconciliationOutboxRecorder;
import com.nguyencongnhat.fincore.shared.config.KafkaInfrastructureConfig;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
class JdbcReconciliationOutboxRecorder implements ReconciliationOutboxRecorder {
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    JdbcReconciliationOutboxRecorder(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    @Override
    public void recordCompleted(ReconciliationRunView run) {
        record(
                run.id(),
                "ReconciliationCompleted",
                Map.of(
                        "runId",
                        run.id(),
                        "reportId",
                        run.reportId(),
                        "provider",
                        run.provider(),
                        "businessDate",
                        run.businessDate(),
                        "matchedCount",
                        run.matchedCount(),
                        "discrepancyCount",
                        run.discrepancyCount(),
                        "totalInternal",
                        run.totalInternal(),
                        "totalProvider",
                        run.totalProvider(),
                        "completedAt",
                        run.completedAt()),
                run.completedAt());
    }

    @Override
    public void recordResolved(DiscrepancyView d) {
        record(
                d.id(),
                "ReconciliationDiscrepancyResolved",
                Map.of(
                        "discrepancyId",
                        d.id(),
                        "runId",
                        d.runId(),
                        "resolvedBy",
                        d.assignedTo(),
                        "resolvedAt",
                        d.resolvedAt()),
                d.resolvedAt());
    }

    private void record(UUID aggregateId, String type, Map<String, Object> payload, Instant now) {
        UUID eventId = UUID.randomUUID();
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("eventId", eventId);
        envelope.put("eventType", type);
        envelope.put("eventVersion", 1);
        envelope.put("aggregateType", "RECONCILIATION");
        envelope.put("aggregateId", aggregateId);
        envelope.put("occurredAt", now);
        envelope.put("correlationId", aggregateId);
        envelope.put("payload", payload);
        try {
            jdbc.update(
                    """
                insert into fincore.outbox_events
                    (id, aggregate_type, aggregate_id, event_type, payload, status, created_at, topic, partition_key)
                values (?, 'RECONCILIATION', ?, ?, cast(? as jsonb), 'PENDING', ?, ?, ?)
                """,
                    eventId,
                    aggregateId.toString(),
                    type,
                    objectMapper.writeValueAsString(envelope),
                    Timestamp.from(now),
                    KafkaInfrastructureConfig.RECONCILIATION_EVENTS_TOPIC,
                    aggregateId.toString());
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("reconciliation event serialization failed", e);
        }
    }
}
