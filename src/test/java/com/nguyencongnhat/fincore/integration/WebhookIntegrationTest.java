package com.nguyencongnhat.fincore.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.nguyencongnhat.fincore.webhook.application.CreatedWebhookSubscription;
import com.nguyencongnhat.fincore.webhook.application.WebhookSecurity;
import com.nguyencongnhat.fincore.webhook.application.WebhookWorker;
import com.nguyencongnhat.fincore.webhook.application.port.in.WebhookUseCase;
import com.nguyencongnhat.fincore.webhook.application.port.out.WebhookRepository;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
class WebhookIntegrationTest extends AbstractIntegrationTest {
    @Autowired private JdbcTemplate jdbc;
    @Autowired private TestRestTemplate rest;
    @Autowired private WebhookUseCase webhooks;
    @Autowired private WebhookRepository repository;
    @Autowired private WebhookWorker worker;

    @Test
    void eventRoutesOnceAndWorkerSendsVerifiableSignatureOutsideClaimTransaction()
            throws Exception {
        AtomicInteger calls = new AtomicInteger();
        AtomicReference<String> body = new AtomicReference<>();
        AtomicReference<String> signature = new AtomicReference<>();
        AtomicReference<String> timestamp = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext(
                "/hook",
                exchange -> {
                    calls.incrementAndGet();
                    body.set(
                            new String(
                                    exchange.getRequestBody().readAllBytes(),
                                    StandardCharsets.UTF_8));
                    signature.set(exchange.getRequestHeaders().getFirst("X-Fincore-Signature"));
                    timestamp.set(exchange.getRequestHeaders().getFirst("X-Fincore-Timestamp"));
                    exchange.sendResponseHeaders(200, -1);
                    exchange.close();
                });
        server.start();
        try {
            UUID ownerId = register("webhook-admin@example.com");
            CreatedWebhookSubscription created =
                    webhooks.create(
                            ownerId,
                            "test-hook",
                            "http://127.0.0.1:" + server.getAddress().getPort() + "/hook",
                            Set.of("PayoutSucceeded"));
            UUID eventId = UUID.randomUUID();
            String payload = "{\"eventId\":\"" + eventId + "\",\"eventType\":\"PayoutSucceeded\"}";
            assertThat(repository.routeEvent(eventId, "PayoutSucceeded", payload, Instant.now()))
                    .isEqualTo(1);
            assertThat(repository.routeEvent(eventId, "PayoutSucceeded", payload, Instant.now()))
                    .isZero();

            assertThat(worker.processBatch()).isEqualTo(1);
            assertThat(calls).hasValue(1);
            assertThat(body.get()).isEqualToIgnoringWhitespace(payload);
            assertThat(signature.get())
                    .isEqualTo(
                            WebhookSecurity.sign(
                                    created.secret(), Long.parseLong(timestamp.get()), body.get()));
            assertThat(
                            jdbc.queryForObject(
                                    "select status from fincore.webhook_deliveries where event_id = ?",
                                    String.class,
                                    eventId))
                    .isEqualTo("DELIVERED");
            assertThat(
                            jdbc.queryForObject(
                                    "select count(*) from fincore.webhook_delivery_attempts where result = 'DELIVERED'",
                                    Integer.class))
                    .isEqualTo(1);

            webhooks.pause(created.subscription().id());
            assertThat(
                            repository.routeEvent(
                                    UUID.randomUUID(), "PayoutSucceeded", payload, Instant.now()))
                    .isZero();
        } finally {
            server.stop(0);
        }
    }

    private UUID register(String email) {
        Map<String, String> credentials = Map.of("email", email, "password", "Secure123");
        rest.postForEntity("/api/v1/auth/register", credentials, Map.class);
        return jdbc.queryForObject(
                "select id from fincore.users where email = ?", UUID.class, email);
    }
}
