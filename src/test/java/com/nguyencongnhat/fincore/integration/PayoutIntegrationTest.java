package com.nguyencongnhat.fincore.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nguyencongnhat.fincore.payout.application.PayoutWorker;
import com.nguyencongnhat.fincore.payout.application.port.out.PayoutRepository;
import com.nguyencongnhat.fincore.payout.domain.PayoutInstruction;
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
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.core.KafkaTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
class PayoutIntegrationTest extends AbstractIntegrationTest {
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private KafkaTemplate<String, String> kafka;
    @Autowired private KafkaListenerEndpointRegistry listenerRegistry;
    @Autowired private PayoutWorker worker;
    @Autowired private PayoutRepository repository;
    @Autowired private TestRestTemplate rest;

    @Test
    void readyBatchCreatesOnePayoutThatSettlesExactlyOnceAndWorkersClaimDistinctRows()
            throws Exception {
        awaitListeners();
        UUID batchId = insertReadyBatch(50_000);
        UUID eventId = UUID.randomUUID();
        String event = envelope(eventId, batchId, 50_000);
        kafka.send(KafkaInfrastructureConfig.SETTLEMENT_EVENTS_TOPIC, event).get();
        kafka.send(KafkaInfrastructureConfig.SETTLEMENT_EVENTS_TOPIC, event).get();
        kafka.send(
                        KafkaInfrastructureConfig.SETTLEMENT_EVENTS_TOPIC,
                        envelope(UUID.randomUUID(), batchId, 50_000))
                .get();
        awaitCount(
                "select count(*) from fincore.payout_instructions where settlement_batch_id = ?",
                batchId,
                1);

        assertThat(worker.processBatch()).isEqualTo(1);
        Map<String, Object> payout =
                jdbc.queryForMap(
                        "select * from fincore.payout_instructions where settlement_batch_id = ?",
                        batchId);
        assertThat(payout.get("status")).isEqualTo("SUCCEEDED");
        assertThat(payout.get("provider_reference")).isNotNull();
        assertThat(
                        jdbc.queryForObject(
                                "select status from fincore.settlement_batches where id = ?",
                                String.class,
                                batchId))
                .isEqualTo("SETTLED");
        assertThat(
                        jdbc.queryForObject(
                                "select count(*) from fincore.payout_attempts where payout_instruction_id = ? and result = 'SUCCEEDED'",
                                Integer.class,
                                payout.get("id")))
                .isEqualTo(1);
        assertThat(
                        jdbc.queryForObject(
                                "select count(*) from fincore.outbox_events where aggregate_id = ? and event_type = 'PayoutSucceeded'",
                                Integer.class,
                                payout.get("id").toString()))
                .isEqualTo(1);

        String customer = registerAndLogin("payout-customer@example.com", false);
        String admin = registerAndLogin("payout-admin@example.com", true);
        ResponseEntity<Map> forbidden =
                rest.exchange(
                        "/api/v1/admin/payouts/" + payout.get("id"),
                        HttpMethod.GET,
                        new HttpEntity<>(bearer(customer)),
                        Map.class);
        assertThat(forbidden.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        ResponseEntity<Map> allowed =
                rest.exchange(
                        "/api/v1/admin/payouts/" + payout.get("id"),
                        HttpMethod.GET,
                        new HttpEntity<>(bearer(admin)),
                        Map.class);
        assertThat(allowed.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(allowed.getBody()).containsEntry("status", "SUCCEEDED");

        UUID firstBatch = insertReadyBatch(10_000);
        UUID secondBatch = insertReadyBatch(20_000);
        insertPayout(firstBatch, 10_000);
        insertPayout(secondBatch, 20_000);
        List<PayoutInstruction> first = repository.claimBatch("worker-a", 1, 5);
        List<PayoutInstruction> second = repository.claimBatch("worker-b", 1, 5);
        Set<UUID> firstIds = first.stream().map(PayoutInstruction::id).collect(Collectors.toSet());
        Set<UUID> secondIds =
                second.stream().map(PayoutInstruction::id).collect(Collectors.toSet());
        assertThat(first).hasSize(1);
        assertThat(second).hasSize(1);
        assertThat(firstIds).doesNotContainAnyElementsOf(secondIds);
    }

    private UUID insertReadyBatch(long amount) {
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();
        jdbc.update(
                """
                insert into fincore.settlement_batches
                    (id, batch_reference, currency, status, item_count, total_amount_minor,
                     version, created_at, closed_at)
                values (?, ?, 'VND', 'READY_FOR_PAYOUT', 1, ?, 0, ?, ?)
                """,
                id,
                "STL-TEST-" + id,
                amount,
                Timestamp.from(now),
                Timestamp.from(now));
        return id;
    }

    private void insertPayout(UUID batchId, long amount) {
        jdbc.update(
                """
                insert into fincore.payout_instructions
                    (id, settlement_batch_id, amount_minor, currency, status, provider,
                     idempotency_key, created_at)
                values (?, ?, ?, 'VND', 'CREATED', 'sandbox', ?, current_timestamp)
                """,
                UUID.randomUUID(),
                batchId,
                amount,
                "settlement-payout:" + batchId);
    }

    private String envelope(UUID eventId, UUID batchId, long amount) throws Exception {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("batchId", batchId);
        payload.put("batchReference", "STL-TEST-" + batchId);
        payload.put("currency", "VND");
        payload.put("itemCount", 1);
        payload.put("totalAmount", amount);
        payload.put("closedAt", Instant.now());
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("eventId", eventId);
        envelope.put("eventType", "SettlementBatchReady");
        envelope.put("eventVersion", 1);
        envelope.put("aggregateType", "SETTLEMENT_BATCH");
        envelope.put("aggregateId", batchId);
        envelope.put("occurredAt", Instant.now());
        envelope.put("correlationId", batchId);
        envelope.put("payload", payload);
        return objectMapper.writeValueAsString(envelope);
    }

    private void awaitCount(String sql, UUID id, int expected) throws InterruptedException {
        for (int attempt = 0; attempt < 200; attempt++) {
            Integer count = jdbc.queryForObject(sql, Integer.class, id);
            if (count != null && count == expected) return;
            Thread.sleep(100);
        }
        throw new AssertionError("timed out waiting for payout ingestion");
    }

    private void awaitListeners() throws InterruptedException {
        for (int attempt = 0; attempt < 200; attempt++) {
            if (listenerRegistry.getListenerContainers().size() >= 3
                    && listenerRegistry.getListenerContainers().stream()
                            .allMatch(c -> c.isRunning() && !c.getAssignedPartitions().isEmpty()))
                return;
            Thread.sleep(100);
        }
        throw new AssertionError("timed out waiting for Kafka listeners");
    }

    private String registerAndLogin(String email, boolean admin) {
        Map<String, String> credentials = Map.of("email", email, "password", "Secure123");
        rest.postForEntity("/api/v1/auth/register", credentials, Map.class);
        if (admin)
            jdbc.update(
                    "insert into fincore.user_roles (user_id, role) select id, 'ADMIN' from fincore.users where email = ?",
                    email);
        return rest.postForEntity("/api/v1/auth/login", credentials, Map.class)
                .getBody()
                .get("accessToken")
                .toString();
    }

    private static HttpHeaders bearer(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return headers;
    }
}
