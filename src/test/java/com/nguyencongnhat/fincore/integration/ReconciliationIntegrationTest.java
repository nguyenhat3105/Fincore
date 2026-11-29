package com.nguyencongnhat.fincore.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.nguyencongnhat.fincore.reconciliation.application.DiscrepancyView;
import com.nguyencongnhat.fincore.reconciliation.application.ProviderReportView;
import com.nguyencongnhat.fincore.reconciliation.application.ReconciliationResultView;
import com.nguyencongnhat.fincore.reconciliation.application.ReconciliationRunView;
import com.nguyencongnhat.fincore.reconciliation.application.port.in.ReconciliationUseCase;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
class ReconciliationIntegrationTest extends AbstractIntegrationTest {
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ReconciliationUseCase reconciliation;

    @Test
    void reportImportIsIdempotentAndRunExplainsMatchesAndDiscrepancies() {
        Instant processed = Instant.parse("2026-11-30T01:00:00Z");
        insertSuccessfulPayout("SBX-A", "key-a", 50_000, processed);
        insertSuccessfulPayout("SBX-B", "key-b", 75_000, processed);
        insertSuccessfulPayout("SBX-C", "key-c", 20_000, processed);
        byte[] csv =
                ("provider_reference,idempotency_key,amount,currency,status,processed_at\n"
                                + "SBX-A,key-a,50000,VND,SUCCEEDED,2026-11-30T01:00:00Z\n"
                                + "SBX-B,key-b,70000,VND,SUCCEEDED,2026-11-30T01:01:00Z\n"
                                + "SBX-D,key-d,30000,VND,SUCCEEDED,2026-11-30T01:02:00Z\n")
                        .getBytes(StandardCharsets.UTF_8);

        ProviderReportView report =
                reconciliation.importCsv("sandbox", LocalDate.of(2026, 11, 30), "report.csv", csv);
        ProviderReportView duplicate =
                reconciliation.importCsv("sandbox", LocalDate.of(2026, 11, 30), "copy.csv", csv);
        assertThat(duplicate.id()).isEqualTo(report.id());
        assertThat(
                        jdbc.queryForObject(
                                "select count(*) from fincore.provider_reports", Integer.class))
                .isEqualTo(1);

        ReconciliationRunView run =
                reconciliation.reconcile(report.id(), Instant.parse("2026-11-30T23:59:59Z"));
        assertThat(run.status()).isEqualTo("COMPLETED");
        assertThat(run.matchedCount()).isEqualTo(1);
        assertThat(run.discrepancyCount()).isEqualTo(3);
        List<ReconciliationResultView> results = reconciliation.results(run.id());
        Set<String> types =
                results.stream()
                        .map(ReconciliationResultView::resultType)
                        .collect(Collectors.toSet());
        assertThat(types)
                .containsExactlyInAnyOrder(
                        "MATCHED",
                        "AMOUNT_MISMATCH",
                        "MISSING_PROVIDER_ENTRY",
                        "UNEXPECTED_PROVIDER_ENTRY");
        assertThat(
                        jdbc.queryForObject(
                                "select count(*) from fincore.outbox_events where event_type = 'ReconciliationCompleted' and aggregate_id = ?",
                                Integer.class,
                                run.id().toString()))
                .isEqualTo(1);

        List<DiscrepancyView> open = reconciliation.discrepancies("OPEN", 20);
        assertThat(open).hasSize(3);
        DiscrepancyView resolved =
                reconciliation.resolve(
                        open.getFirst().id(),
                        "admin-test",
                        "provider confirmed the variance",
                        false);
        assertThat(resolved.status()).isEqualTo("RESOLVED");
        assertThat(
                        jdbc.queryForObject(
                                "select count(*) from fincore.audit_logs where action = 'RECONCILIATION_DISCREPANCY_RESOLVED'",
                                Integer.class))
                .isEqualTo(1);
    }

    private void insertSuccessfulPayout(
            String reference, String key, long amount, Instant processed) {
        UUID batchId = UUID.randomUUID();
        jdbc.update(
                """
                insert into fincore.settlement_batches
                    (id, batch_reference, currency, status, item_count, total_amount_minor,
                     version, created_at, closed_at, settled_at)
                values (?, ?, 'VND', 'SETTLED', 1, ?, 0, ?, ?, ?)
                """,
                batchId,
                "STL-" + batchId,
                amount,
                Timestamp.from(processed.minusSeconds(60)),
                Timestamp.from(processed.minusSeconds(30)),
                Timestamp.from(processed));
        jdbc.update(
                """
                insert into fincore.payout_instructions
                    (id, settlement_batch_id, amount_minor, currency, status, provider,
                     idempotency_key, provider_reference, attempt_count, version, created_at, processed_at)
                values (?, ?, ?, 'VND', 'SUCCEEDED', 'sandbox', ?, ?, 1, 1, ?, ?)
                """,
                UUID.randomUUID(),
                batchId,
                amount,
                key,
                reference,
                Timestamp.from(processed.minusSeconds(30)),
                Timestamp.from(processed));
    }
}
