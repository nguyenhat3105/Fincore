package com.nguyencongnhat.fincore.integration;

import static com.nguyencongnhat.fincore.shared.config.KafkaInfrastructureConfig.DOMAIN_EVENTS_TOPIC;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
class InfrastructureIntegrationTest extends AbstractIntegrationTest {

    @Autowired private JdbcTemplate jdbcTemplate;

    @Autowired private Flyway flyway;

    @Autowired private StringRedisTemplate redisTemplate;

    @Autowired private KafkaTemplate<String, String> kafkaTemplate;

    @Autowired private TestRestTemplate restTemplate;

    @Test
    void applicationStartsWithInfrastructureDependencies() {
        assertThat(jdbcTemplate.queryForObject("select 1", Integer.class)).isEqualTo(1);
        assertThat(redisTemplate.getConnectionFactory()).isNotNull();
        assertThat(KAFKA.isRunning()).isTrue();
    }

    @Test
    void flywayCreatesPlatformTablesWithoutPendingMigrations() {
        assertThat(flyway.info().pending()).isEmpty();
        assertThat(tableExists("fincore.outbox_events")).isTrue();
        assertThat(tableExists("fincore.audit_logs")).isTrue();
    }

    @Test
    void outboxRejectsInvalidStatusAndNegativeRetryCount() {
        assertThatThrownBy(
                        () ->
                                insertOutboxEvent(
                                        UUID.randomUUID(), "UNKNOWN", 0, "{\"type\":\"test\"}"))
                .isInstanceOf(DataAccessException.class);

        assertThatThrownBy(
                        () ->
                                insertOutboxEvent(
                                        UUID.randomUUID(), "PENDING", -1, "{\"type\":\"test\"}"))
                .isInstanceOf(DataAccessException.class);
    }

    @Test
    void auditMetadataDefaultsToEmptyJsonObject() {
        UUID auditId = UUID.randomUUID();
        jdbcTemplate.update(
                """
                insert into fincore.audit_logs
                    (id, actor_type, action, resource_type)
                values (?, 'SYSTEM', 'TEST_ACTION', 'TEST_RESOURCE')
                """,
                auditId);

        String metadata =
                jdbcTemplate.queryForObject(
                        "select metadata::text from fincore.audit_logs where id = ?",
                        String.class,
                        auditId);
        assertThat(metadata).isEqualTo("{}");
    }

    @Test
    void redisStoresValueWithTimeToLive() {
        String key = "fincore:test:" + UUID.randomUUID();
        redisTemplate.opsForValue().set(key, "available", Duration.ofSeconds(30));

        assertThat(redisTemplate.opsForValue().get(key)).isEqualTo("available");
        assertThat(redisTemplate.getExpire(key, TimeUnit.SECONDS)).isBetween(1L, 30L);
    }

    @Test
    void kafkaPublishesAndConsumesSmokeTestEvent() throws Exception {
        String key = UUID.randomUUID().toString();
        String payload = "{\"eventType\":\"InfrastructureSmokeTest\"}";

        try (KafkaConsumer<String, String> consumer = createConsumer()) {
            consumer.subscribe(Set.of(DOMAIN_EVENTS_TOPIC));
            consumer.poll(Duration.ofMillis(500));
            kafkaTemplate.send(DOMAIN_EVENTS_TOPIC, key, payload).get(10, TimeUnit.SECONDS);

            boolean received = false;
            long deadline = System.nanoTime() + Duration.ofSeconds(10).toNanos();
            while (!received && System.nanoTime() < deadline) {
                for (var record :
                        consumer.poll(Duration.ofMillis(500)).records(DOMAIN_EVENTS_TOPIC)) {
                    if (key.equals(record.key()) && payload.equals(record.value())) {
                        received = true;
                        break;
                    }
                }
            }

            assertThat(received).isTrue();
        }
    }

    @Test
    void publicHealthEndpointIsUpWithoutExposingCredentials() {
        ResponseEntity<String> response =
                restTemplate.getForEntity("/actuator/health", String.class);
        ResponseEntity<String> liveness =
                restTemplate.getForEntity("/actuator/health/liveness", String.class);
        ResponseEntity<String> readiness =
                restTemplate.getForEntity("/actuator/health/readiness", String.class);

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(liveness.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(readiness.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(liveness.getBody()).contains("\"status\":\"UP\"");
        assertThat(readiness.getBody()).contains("\"status\":\"UP\"");
        assertThat(response.getBody())
                .contains("\"status\":\"UP\"")
                .doesNotContain("fincore-test")
                .doesNotContain("jdbc:postgresql")
                .doesNotContain(KAFKA.getBootstrapServers());
    }

    private boolean tableExists(String qualifiedTableName) {
        return Boolean.TRUE.equals(
                jdbcTemplate.queryForObject(
                        "select to_regclass(?) is not null", Boolean.class, qualifiedTableName));
    }

    private void insertOutboxEvent(UUID id, String status, int retryCount, String payload) {
        jdbcTemplate.update(
                """
                insert into fincore.outbox_events
                    (id, aggregate_type, aggregate_id, event_type, payload, status, retry_count)
                values (?, 'TEST', 'aggregate-1', 'TestEvent', cast(? as jsonb), ?, ?)
                """,
                id,
                payload,
                status,
                retryCount);
    }

    private KafkaConsumer<String, String> createConsumer() {
        Map<String, Object> properties = new HashMap<>();
        properties.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers());
        properties.put(ConsumerConfig.GROUP_ID_CONFIG, "fincore-smoke-" + UUID.randomUUID());
        properties.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        properties.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        properties.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        return new KafkaConsumer<>(properties);
    }
}
