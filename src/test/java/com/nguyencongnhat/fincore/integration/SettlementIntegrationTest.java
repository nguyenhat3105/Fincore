package com.nguyencongnhat.fincore.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nguyencongnhat.fincore.settlement.application.SettlementBatchView;
import com.nguyencongnhat.fincore.settlement.application.port.in.CreateSettlementBatchUseCase;
import com.nguyencongnhat.fincore.shared.config.KafkaInfrastructureConfig;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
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
class SettlementIntegrationTest extends AbstractIntegrationTest {
    @Autowired private TestRestTemplate rest;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private KafkaTemplate<String, String> kafka;
    @Autowired private CreateSettlementBatchUseCase createBatch;
    @Autowired private KafkaListenerEndpointRegistry listenerRegistry;

    @Test
    void completedTransfersAreIngestedOnceBatchedConcurrentlyAndClosedByAdmin() throws Exception {
        awaitListeners();
        String customer = registerAndLogin("settlement-customer@example.com", false);
        String admin = registerAndLogin("settlement-admin@example.com", true);

        UUID duplicateEventId = UUID.randomUUID();
        String duplicateEnvelope = envelope(duplicateEventId, UUID.randomUUID(), 10_000);
        kafka.send(KafkaInfrastructureConfig.TRANSFER_EVENTS_TOPIC, duplicateEnvelope).get();
        kafka.send(KafkaInfrastructureConfig.TRANSFER_EVENTS_TOPIC, duplicateEnvelope).get();
        for (int index = 0; index < 4; index++) {
            kafka.send(
                            KafkaInfrastructureConfig.TRANSFER_EVENTS_TOPIC,
                            envelope(UUID.randomUUID(), UUID.randomUUID(), 20_000 + index))
                    .get();
        }
        awaitCount("select count(*) from fincore.settlement_items", 5);
        assertThat(
                        jdbc.queryForObject(
                                "select count(*) from fincore.event_inbox where consumer_name = 'fincore-settlement-v1'",
                                Integer.class))
                .isEqualTo(5);

        ResponseEntity<Map> forbidden =
                rest.exchange(
                        "/api/v1/admin/settlement-batches",
                        HttpMethod.POST,
                        new HttpEntity<>(
                                Map.of("currency", "VND", "maxItems", 1), bearer(customer)),
                        Map.class);
        assertThat(forbidden.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        List<SettlementBatchView> concurrent;
        try (var executor = Executors.newFixedThreadPool(2)) {
            List<Callable<SettlementBatchView>> calls =
                    List.of(() -> createBatch.create("VND", 2), () -> createBatch.create("VND", 2));
            concurrent = executor.invokeAll(calls).stream().map(this::result).toList();
        }
        assertThat(concurrent).hasSize(2).allMatch(batch -> batch.itemCount() == 2);
        assertThat(
                        jdbc.queryForObject(
                                "select count(distinct transfer_id) from fincore.settlement_items where batch_id is not null",
                                Integer.class))
                .isEqualTo(4);

        UUID batchId = concurrent.getFirst().id();
        ResponseEntity<Map> closed =
                rest.exchange(
                        "/api/v1/admin/settlement-batches/" + batchId + "/close",
                        HttpMethod.POST,
                        new HttpEntity<>(bearer(admin)),
                        Map.class);
        assertThat(closed.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(closed.getBody()).containsEntry("status", "READY_FOR_PAYOUT");
        long itemTotal =
                jdbc.queryForObject(
                        "select sum(amount_minor) from fincore.settlement_items where batch_id = ?",
                        Long.class,
                        batchId);
        assertThat(((Number) closed.getBody().get("totalAmount")).longValue()).isEqualTo(itemTotal);
        assertThat(
                        jdbc.queryForObject(
                                "select count(*) from fincore.outbox_events where aggregate_id = ? and event_type = 'SettlementBatchReady'",
                                Integer.class,
                                batchId.toString()))
                .isEqualTo(1);

        ResponseEntity<List> items =
                rest.exchange(
                        "/api/v1/admin/settlement-batches/" + batchId + "/items",
                        HttpMethod.GET,
                        new HttpEntity<>(bearer(admin)),
                        List.class);
        assertThat(items.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(items.getBody()).hasSize(2);
    }

    private SettlementBatchView result(java.util.concurrent.Future<SettlementBatchView> future) {
        try {
            return future.get();
        } catch (Exception exception) {
            throw new AssertionError(exception);
        }
    }

    private String envelope(UUID eventId, UUID transferId, long amount) throws Exception {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("transferId", transferId);
        payload.put("sourceWalletId", UUID.randomUUID());
        payload.put("destinationWalletId", UUID.randomUUID());
        payload.put("amount", amount);
        payload.put("currency", "VND");
        payload.put("completedAt", Instant.now());
        Map<String, Object> event = new LinkedHashMap<>();
        event.put("eventId", eventId);
        event.put("eventType", "TransferCompleted");
        event.put("eventVersion", 1);
        event.put("aggregateType", "TRANSFER");
        event.put("aggregateId", transferId);
        event.put("occurredAt", Instant.now());
        event.put("correlationId", transferId);
        event.put("payload", payload);
        return objectMapper.writeValueAsString(event);
    }

    private String registerAndLogin(String email, boolean admin) {
        Map<String, String> credentials = Map.of("email", email, "password", "Secure123");
        rest.postForEntity("/api/v1/auth/register", credentials, Map.class);
        if (admin) {
            jdbc.update(
                    """
                    insert into fincore.user_roles (user_id, role)
                    select id, 'ADMIN' from fincore.users where email = ?
                    """,
                    email);
        }
        return rest.postForEntity("/api/v1/auth/login", credentials, Map.class)
                .getBody()
                .get("accessToken")
                .toString();
    }

    private void awaitCount(String sql, int expected) throws InterruptedException {
        for (int attempt = 0; attempt < 100; attempt++) {
            Integer count = jdbc.queryForObject(sql, Integer.class);
            if (count != null && count == expected) return;
            Thread.sleep(100);
        }
        throw new AssertionError("timed out waiting for settlement ingestion");
    }

    private void awaitListeners() throws InterruptedException {
        for (int attempt = 0; attempt < 200; attempt++) {
            if (listenerRegistry.getListenerContainers().size() >= 2
                    && listenerRegistry.getListenerContainers().stream()
                            .allMatch(
                                    container ->
                                            container.isRunning()
                                                    && !container
                                                            .getAssignedPartitions()
                                                            .isEmpty())) {
                return;
            }
            Thread.sleep(100);
        }
        throw new AssertionError("timed out waiting for Kafka listener assignment");
    }

    private static HttpHeaders bearer(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return headers;
    }
}
