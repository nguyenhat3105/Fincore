package com.nguyencongnhat.fincore.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
class WalletLedgerIntegrationTest extends AbstractIntegrationTest {
    @Autowired private TestRestTemplate rest;
    @Autowired private JdbcTemplate jdbc;

    @Test
    void authenticatedWalletAndDoubleEntryLedgerFlowIsConsistentAndIdempotent() {
        String ownerToken = registerAndLogin("wallet-owner@example.com");
        HttpHeaders ownerHeaders = bearer(ownerToken);

        ResponseEntity<Map> created =
                rest.exchange(
                        "/api/v1/wallets",
                        HttpMethod.POST,
                        new HttpEntity<>(Map.of("currency", "vnd"), ownerHeaders),
                        Map.class);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(created.getBody())
                .containsEntry("currency", "VND")
                .containsEntry("status", "ACTIVE");
        UUID walletId = UUID.fromString(created.getBody().get("id").toString());

        assertThat(
                        jdbc.queryForObject(
                                """
                                select count(*) from fincore.ledger_accounts
                                where owner_type = 'WALLET' and owner_id = ? and currency = 'VND'
                                """,
                                Integer.class,
                                walletId))
                .isEqualTo(1);

        ResponseEntity<Map> duplicate =
                rest.exchange(
                        "/api/v1/wallets",
                        HttpMethod.POST,
                        new HttpEntity<>(Map.of("currency", "VND"), ownerHeaders),
                        Map.class);
        assertThat(duplicate.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        HttpHeaders depositHeaders = bearer(ownerToken);
        depositHeaders.set("Idempotency-Key", "deposit-day5-001");
        ResponseEntity<Map> deposit =
                rest.exchange(
                        "/api/v1/wallets/" + walletId + "/test-deposits",
                        HttpMethod.POST,
                        new HttpEntity<>(
                                Map.of("amount", 100_000, "currency", "VND"), depositHeaders),
                        Map.class);
        assertThat(deposit.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        String journalId = deposit.getBody().get("journalEntryId").toString();

        Map<String, Object> totals =
                jdbc.queryForMap(
                        """
                        select
                          sum(case when direction = 'DEBIT' then amount_minor else 0 end) debit,
                          sum(case when direction = 'CREDIT' then amount_minor else 0 end) credit,
                          count(*) posting_count
                        from fincore.ledger_postings where journal_entry_id = ?
                        """,
                        UUID.fromString(journalId));
        assertThat(((Number) totals.get("debit")).longValue()).isEqualTo(100_000);
        assertThat(((Number) totals.get("credit")).longValue()).isEqualTo(100_000);
        assertThat(((Number) totals.get("posting_count")).longValue()).isEqualTo(2);

        ResponseEntity<Map> retried =
                rest.exchange(
                        "/api/v1/wallets/" + walletId + "/test-deposits",
                        HttpMethod.POST,
                        new HttpEntity<>(
                                Map.of("amount", 100_000, "currency", "VND"), depositHeaders),
                        Map.class);
        assertThat(retried.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(retried.getBody()).containsEntry("journalEntryId", journalId);
        assertThat(
                        jdbc.queryForObject(
                                "select count(*) from fincore.journal_entries where idempotency_key = ?",
                                Integer.class,
                                "deposit-day5-001"))
                .isEqualTo(1);

        ResponseEntity<Map> balance =
                rest.exchange(
                        "/api/v1/wallets/" + walletId + "/balance",
                        HttpMethod.GET,
                        new HttpEntity<>(ownerHeaders),
                        Map.class);
        assertThat(balance.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((Number) balance.getBody().get("amount")).longValue()).isEqualTo(100_000);

        String otherToken = registerAndLogin("other-wallet-user@example.com");
        ResponseEntity<Map> hidden =
                rest.exchange(
                        "/api/v1/wallets/" + walletId,
                        HttpMethod.GET,
                        new HttpEntity<>(bearer(otherToken)),
                        Map.class);
        assertThat(hidden.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        assertThat(
                        jdbc.queryForObject(
                                "select count(*) from fincore.audit_logs where action in ('WALLET_CREATED', 'LEDGER_JOURNAL_POSTED')",
                                Integer.class))
                .isEqualTo(2);
    }

    private String registerAndLogin(String email) {
        Map<String, String> credentials = Map.of("email", email, "password", "Secure123");
        assertThat(
                        rest.postForEntity("/api/v1/auth/register", credentials, Map.class)
                                .getStatusCode())
                .isEqualTo(HttpStatus.CREATED);
        ResponseEntity<Map> login =
                rest.postForEntity("/api/v1/auth/login", credentials, Map.class);
        assertThat(login.getStatusCode()).isEqualTo(HttpStatus.OK);
        return login.getBody().get("accessToken").toString();
    }

    private static HttpHeaders bearer(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        headers.setAccept(List.of(MediaType.APPLICATION_JSON));
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }
}
