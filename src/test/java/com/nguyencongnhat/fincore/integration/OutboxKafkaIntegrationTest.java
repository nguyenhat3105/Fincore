package com.nguyencongnhat.fincore.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nguyencongnhat.fincore.outbox.application.OutboxPublisher;
import com.nguyencongnhat.fincore.outbox.application.port.out.OutboxRepository;
import com.nguyencongnhat.fincore.outbox.domain.OutboxEvent;
import com.nguyencongnhat.fincore.shared.config.KafkaInfrastructureConfig;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
class OutboxKafkaIntegrationTest extends AbstractIntegrationTest {
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private OutboxPublisher publisher;
    @Autowired private OutboxRepository repository;
    @Autowired private KafkaTemplate<String, String> kafka;

    @Test
    void outboxPublishesToKafkaAndInboxDeduplicatesWhileWorkersClaimDistinctRows()
            throws Exception {
        UUID eventId = UUID.randomUUID();
        String aggregateId = UUID.randomUUID().toString();
        String envelope = envelope(eventId, aggregateId);
        insertPending(eventId, aggregateId, envelope);

        assertThat(publisher.publishBatch()).isEqualTo(1);
        awaitCount(
                "select count(*) from fincore.event_inbox where event_id = ? and status = 'PROCESSED'",
                eventId,
                1);
        assertThat(
                        jdbc.queryForObject(
                                "select status from fincore.outbox_events where id = ?",
                                String.class,
                                eventId))
                .isEqualTo("PUBLISHED");

        kafka.send(KafkaInfrastructureConfig.TRANSFER_EVENTS_TOPIC, aggregateId, envelope).get();
        kafka.send(KafkaInfrastructureConfig.TRANSFER_EVENTS_TOPIC, aggregateId, envelope).get();
        Thread.sleep(500);
        assertThat(
                        jdbc.queryForObject(
                                "select count(*) from fincore.event_inbox where event_id = ?",
                                Integer.class,
                                eventId))
                .isEqualTo(1);

        for (int index = 0; index < 4; index++) {
            UUID id = UUID.randomUUID();
            insertPending(id, "aggregate-" + index, envelope(id, "aggregate-" + index));
        }
        List<OutboxEvent> first = repository.claimBatch("worker-a", 2, 8);
        List<OutboxEvent> second = repository.claimBatch("worker-b", 2, 8);
        Set<UUID> firstIds = first.stream().map(OutboxEvent::id).collect(Collectors.toSet());
        Set<UUID> secondIds = second.stream().map(OutboxEvent::id).collect(Collectors.toSet());
        assertThat(first).hasSize(2);
        assertThat(second).hasSize(2);
        assertThat(firstIds).doesNotContainAnyElementsOf(secondIds);

        UUID staleId = first.getFirst().id();
        jdbc.update(
                """
                update fincore.outbox_events
                set processing_started_at = current_timestamp - interval '10 minutes'
                where id = ?
                """,
                staleId);
        assertThat(publisher.recoverStale()).isEqualTo(1);
        assertThat(
                        jdbc.queryForObject(
                                "select status from fincore.outbox_events where id = ?",
                                String.class,
                                staleId))
                .isEqualTo("FAILED");
    }

    private void insertPending(UUID eventId, String aggregateId, String payload) {
        jdbc.update(
                """
                insert into fincore.outbox_events
                    (id, aggregate_type, aggregate_id, event_type, payload, status, created_at,
                     topic, partition_key)
                values (?, 'TRANSFER', ?, 'TransferCompleted', cast(? as jsonb), 'PENDING', ?, ?, ?)
                """,
                eventId,
                aggregateId,
                payload,
                Timestamp.from(Instant.now()),
                KafkaInfrastructureConfig.TRANSFER_EVENTS_TOPIC,
                aggregateId);
    }

    private String envelope(UUID eventId, String aggregateId) throws Exception {
        Map<String, Object> event = new LinkedHashMap<>();
        event.put("eventId", eventId);
        event.put("eventType", "TransferCompleted");
        event.put("eventVersion", 1);
        event.put("aggregateType", "TRANSFER");
        event.put("aggregateId", aggregateId);
        event.put("occurredAt", Instant.now());
        event.put("correlationId", aggregateId);
        event.put("payload", Map.of("transferId", aggregateId));
        return objectMapper.writeValueAsString(event);
    }

    private void awaitCount(String sql, UUID eventId, int expected) throws InterruptedException {
        for (int attempt = 0; attempt < 50; attempt++) {
            Integer count = jdbc.queryForObject(sql, Integer.class, eventId);
            if (count != null && count == expected) return;
            Thread.sleep(100);
        }
        throw new AssertionError("timed out waiting for inbox processing");
    }
}
