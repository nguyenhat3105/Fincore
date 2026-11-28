package com.nguyencongnhat.fincore.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
class TransferIntegrationTest extends AbstractIntegrationTest {
    @Autowired private TestRestTemplate rest;
    @Autowired private JdbcTemplate jdbc;

    @Test
    void p2pTransferIsBalancedIdempotentAuthorizedAndPreventsConcurrentOverspend()
            throws Exception {
        String senderToken = registerAndLogin("transfer-sender@example.com");
        String receiverToken = registerAndLogin("transfer-receiver@example.com");
        String thirdToken = registerAndLogin("transfer-third@example.com");

        UUID senderVnd = createWallet(senderToken, "VND");
        UUID receiverVnd = createWallet(receiverToken, "VND");
        deposit(senderToken, senderVnd, 100_000, "fund-vnd", "VND");

        ResponseEntity<Map> completed =
                transfer(senderToken, senderVnd, receiverVnd, 40_000, "VND", "p2p-001");
        assertThat(completed.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(completed.getBody()).containsEntry("status", "COMPLETED");
        String transferId = completed.getBody().get("id").toString();
        String journalId = completed.getBody().get("journalEntryId").toString();

        ResponseEntity<Map> retry =
                transfer(senderToken, senderVnd, receiverVnd, 40_000, "VND", "p2p-001");
        assertThat(retry.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(retry.getBody()).containsEntry("id", transferId);

        ResponseEntity<Map> conflict =
                transfer(senderToken, senderVnd, receiverVnd, 30_000, "VND", "p2p-001");
        assertThat(conflict.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        ResponseEntity<Map> insufficient =
                transfer(senderToken, senderVnd, receiverVnd, 70_000, "VND", "p2p-002");
        assertThat(insufficient.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(insufficient.getBody()).containsEntry("code", "INSUFFICIENT_FUNDS");

        ResponseEntity<Map> self =
                transfer(senderToken, senderVnd, senderVnd, 1, "VND", "p2p-self");
        assertThat(self.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);

        assertThat(balance(senderToken, senderVnd)).isEqualTo(60_000);
        assertThat(balance(receiverToken, receiverVnd)).isEqualTo(40_000);
        assertJournalBalanced(UUID.fromString(journalId), 40_000);
        assertThat(
                        jdbc.queryForObject(
                                "select count(*) from fincore.outbox_events where aggregate_id = ? and event_type = 'TransferCompleted' and status = 'PENDING'",
                                Integer.class,
                                transferId))
                .isEqualTo(1);

        ResponseEntity<Map> hidden =
                rest.exchange(
                        "/api/v1/transfers/" + transferId,
                        HttpMethod.GET,
                        new HttpEntity<>(bearer(receiverToken)),
                        Map.class);
        assertThat(hidden.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        ResponseEntity<List> history =
                rest.exchange(
                        "/api/v1/transfers?limit=20",
                        HttpMethod.GET,
                        new HttpEntity<>(bearer(senderToken)),
                        List.class);
        assertThat(history.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(history.getBody()).hasSize(1);

        UUID senderUsd = createWallet(senderToken, "USD");
        UUID receiverUsd = createWallet(receiverToken, "USD");
        UUID thirdUsd = createWallet(thirdToken, "USD");
        deposit(senderToken, senderUsd, 10_000, "fund-usd", "USD");

        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            List<Callable<ResponseEntity<Map>>> calls =
                    List.of(
                            () ->
                                    transfer(
                                            senderToken,
                                            senderUsd,
                                            receiverUsd,
                                            8_000,
                                            "USD",
                                            "concurrent-a"),
                            () ->
                                    transfer(
                                            senderToken,
                                            senderUsd,
                                            thirdUsd,
                                            8_000,
                                            "USD",
                                            "concurrent-b"));
            List<Future<ResponseEntity<Map>>> futures = executor.invokeAll(calls);
            List<HttpStatus> statuses =
                    futures.stream()
                            .map(
                                    future -> {
                                        try {
                                            return (HttpStatus) future.get().getStatusCode();
                                        } catch (Exception exception) {
                                            throw new AssertionError(exception);
                                        }
                                    })
                            .toList();
            assertThat(statuses)
                    .containsExactlyInAnyOrder(HttpStatus.CREATED, HttpStatus.UNPROCESSABLE_ENTITY);
        }
        assertThat(balance(senderToken, senderUsd)).isEqualTo(2_000);
        assertThat(balance(receiverToken, receiverUsd) + balance(thirdToken, thirdUsd))
                .isEqualTo(8_000);
        assertThat(
                        jdbc.queryForObject(
                                "select count(*) from fincore.audit_logs where action = 'TRANSFER_COMPLETED'",
                                Integer.class))
                .isEqualTo(2);
    }

    private String registerAndLogin(String email) {
        Map<String, String> credentials = Map.of("email", email, "password", "Secure123");
        rest.postForEntity("/api/v1/auth/register", credentials, Map.class);
        return rest.postForEntity("/api/v1/auth/login", credentials, Map.class)
                .getBody()
                .get("accessToken")
                .toString();
    }

    private UUID createWallet(String token, String currency) {
        ResponseEntity<Map> response =
                rest.exchange(
                        "/api/v1/wallets",
                        HttpMethod.POST,
                        new HttpEntity<>(Map.of("currency", currency), bearer(token)),
                        Map.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return UUID.fromString(response.getBody().get("id").toString());
    }

    private void deposit(String token, UUID wallet, long amount, String key, String currency) {
        HttpHeaders headers = bearer(token);
        headers.set("Idempotency-Key", key);
        assertThat(
                        rest.exchange(
                                        "/api/v1/wallets/" + wallet + "/test-deposits",
                                        HttpMethod.POST,
                                        new HttpEntity<>(
                                                Map.of("amount", amount, "currency", currency),
                                                headers),
                                        Map.class)
                                .getStatusCode())
                .isEqualTo(HttpStatus.CREATED);
    }

    private ResponseEntity<Map> transfer(
            String token, UUID source, UUID destination, long amount, String currency, String key) {
        HttpHeaders headers = bearer(token);
        headers.set("Idempotency-Key", key);
        return rest.exchange(
                "/api/v1/transfers",
                HttpMethod.POST,
                new HttpEntity<>(
                        Map.of(
                                "sourceWalletId",
                                source,
                                "destinationWalletId",
                                destination,
                                "amount",
                                amount,
                                "currency",
                                currency),
                        headers),
                Map.class);
    }

    private long balance(String token, UUID wallet) {
        Map body =
                rest.exchange(
                                "/api/v1/wallets/" + wallet + "/balance",
                                HttpMethod.GET,
                                new HttpEntity<>(bearer(token)),
                                Map.class)
                        .getBody();
        return ((Number) body.get("amount")).longValue();
    }

    private void assertJournalBalanced(UUID journalId, long amount) {
        Map<String, Object> totals =
                jdbc.queryForMap(
                        """
                        select
                          sum(case when direction = 'DEBIT' then amount_minor else 0 end) debit,
                          sum(case when direction = 'CREDIT' then amount_minor else 0 end) credit,
                          count(*) posting_count
                        from fincore.ledger_postings where journal_entry_id = ?
                        """,
                        journalId);
        assertThat(((Number) totals.get("debit")).longValue()).isEqualTo(amount);
        assertThat(((Number) totals.get("credit")).longValue()).isEqualTo(amount);
        assertThat(((Number) totals.get("posting_count")).longValue()).isEqualTo(2);
    }

    private static HttpHeaders bearer(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return headers;
    }
}
