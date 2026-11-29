package com.nguyencongnhat.fincore.reconciliation.infrastructure.persistence;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nguyencongnhat.fincore.reconciliation.application.*;
import com.nguyencongnhat.fincore.reconciliation.application.port.out.ReconciliationRepository;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class JdbcReconciliationRepositoryAdapter implements ReconciliationRepository {
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    JdbcReconciliationRepositoryAdapter(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    @Override
    public ProviderReportView saveReport(
            String provider,
            LocalDate date,
            String fileName,
            String checksum,
            String currency,
            long total,
            List<ProviderReportEntryData> entries,
            Instant now) {
        UUID id = UUID.randomUUID();
        jdbc.update(
                """
                insert into fincore.provider_reports
                    (id, provider, business_date, file_name, checksum, status, entry_count,
                     total_amount_minor, currency, imported_at)
                values (?, ?, ?, ?, ?, 'IMPORTED', ?, ?, ?, ?)
                """,
                id,
                provider,
                date,
                fileName,
                checksum,
                entries.size(),
                total,
                currency,
                Timestamp.from(now));
        for (ProviderReportEntryData entry : entries) {
            try {
                jdbc.update(
                        """
                        insert into fincore.provider_report_entries
                            (id, report_id, line_number, provider_reference, idempotency_key,
                             amount_minor, currency, provider_status, provider_processed_at, raw_payload)
                        values (?, ?, ?, ?, ?, ?, ?, ?, ?, cast(? as jsonb))
                        """,
                        UUID.randomUUID(),
                        id,
                        entry.lineNumber(),
                        entry.providerReference(),
                        entry.idempotencyKey(),
                        entry.amount(),
                        entry.currency(),
                        entry.status(),
                        Timestamp.from(entry.processedAt()),
                        objectMapper.writeValueAsString(entry));
            } catch (Exception e) {
                throw new IllegalStateException("report entry serialization failed", e);
            }
        }
        return report(id).orElseThrow();
    }

    @Override
    public Optional<ProviderReportView> findReportByChecksum(String provider, String checksum) {
        return jdbc
                .query(
                        "select * from fincore.provider_reports where provider = ? and checksum = ?",
                        (rs, row) -> reportView(rs),
                        provider,
                        checksum)
                .stream()
                .findFirst();
    }

    @Override
    public List<ProviderReportView> reports(int limit) {
        return jdbc.query(
                "select * from fincore.provider_reports order by imported_at desc limit ?",
                (rs, row) -> reportView(rs),
                limit);
    }

    @Override
    public ReconciliationRunView reconcile(UUID reportId, Instant cutoff, Instant now) {
        ProviderReportView report =
                report(reportId).orElseThrow(ReconciliationNotFoundException::new);
        UUID runId = UUID.randomUUID();
        jdbc.update(
                """
                insert into fincore.reconciliation_runs
                    (id, report_id, provider, business_date, cutoff_at, status, started_at, created_at)
                values (?, ?, ?, ?, ?, 'RUNNING', ?, ?)
                """,
                runId,
                reportId,
                report.provider(),
                report.businessDate(),
                Timestamp.from(cutoff),
                Timestamp.from(now),
                Timestamp.from(now));

        jdbc.update(
                """
                insert into fincore.reconciliation_results
                    (id, run_id, payout_id, provider_entry_id, result_type,
                     internal_amount_minor, provider_amount_minor, internal_currency,
                     provider_currency, internal_status, provider_status, created_at)
                select gen_random_uuid(), ?, payout.id, entry.id,
                    case
                      when payout.id is null then 'UNEXPECTED_PROVIDER_ENTRY'
                      when payout.amount_minor <> entry.amount_minor then 'AMOUNT_MISMATCH'
                      when payout.currency <> entry.currency then 'CURRENCY_MISMATCH'
                      when payout.status <> entry.provider_status then 'STATUS_MISMATCH'
                      else 'MATCHED'
                    end,
                    payout.amount_minor, entry.amount_minor, payout.currency, entry.currency,
                    payout.status, entry.provider_status, ?
                from fincore.provider_report_entries entry
                left join fincore.payout_instructions payout
                  on payout.provider_reference = entry.provider_reference
                  or (entry.provider_reference is null and payout.idempotency_key = entry.idempotency_key)
                where entry.report_id = ?
                """,
                runId,
                Timestamp.from(now),
                reportId);

        jdbc.update(
                """
                insert into fincore.reconciliation_results
                    (id, run_id, payout_id, result_type, internal_amount_minor,
                     internal_currency, internal_status, created_at)
                select gen_random_uuid(), ?, payout.id, 'MISSING_PROVIDER_ENTRY', payout.amount_minor,
                       payout.currency, payout.status, ?
                from fincore.payout_instructions payout
                where payout.processed_at <= ? and payout.status in ('SUCCEEDED', 'FAILED')
                  and not exists (
                    select 1 from fincore.provider_report_entries entry
                    where entry.report_id = ? and (
                      entry.provider_reference = payout.provider_reference
                      or (entry.provider_reference is null and entry.idempotency_key = payout.idempotency_key)
                    )
                  )
                """,
                runId,
                Timestamp.from(now),
                Timestamp.from(cutoff),
                reportId);

        jdbc.update(
                """
                insert into fincore.reconciliation_discrepancies
                    (id, run_id, result_id, type, severity, status, created_at)
                select gen_random_uuid(), ?, result.id, result.result_type,
                    case when result.result_type in ('AMOUNT_MISMATCH', 'CURRENCY_MISMATCH') then 'CRITICAL' else 'HIGH' end,
                    'OPEN', ?
                from fincore.reconciliation_results result
                where result.run_id = ? and result.result_type <> 'MATCHED'
                """,
                runId,
                Timestamp.from(now),
                runId);

        jdbc.update(
                """
                update fincore.reconciliation_runs run set
                    status = 'COMPLETED', completed_at = ?, version = version + 1,
                    matched_count = summary.matched_count,
                    discrepancy_count = summary.discrepancy_count,
                    total_internal_minor = summary.total_internal,
                    total_provider_minor = summary.total_provider
                from (
                    select count(*) filter (where result_type = 'MATCHED')::integer matched_count,
                           count(*) filter (where result_type <> 'MATCHED')::integer discrepancy_count,
                           coalesce(sum(internal_amount_minor) filter (where payout_id is not null), 0)::bigint total_internal,
                           coalesce(sum(provider_amount_minor) filter (where provider_entry_id is not null), 0)::bigint total_provider
                    from fincore.reconciliation_results where run_id = ?
                ) summary where run.id = ?
                """,
                Timestamp.from(now),
                runId,
                runId);
        return run(runId).orElseThrow();
    }

    @Override
    public List<ReconciliationRunView> runs(int limit) {
        return jdbc.query(
                "select * from fincore.reconciliation_runs order by created_at desc limit ?",
                (rs, row) -> runView(rs),
                limit);
    }

    @Override
    public Optional<ReconciliationRunView> run(UUID id) {
        return jdbc
                .query(
                        "select * from fincore.reconciliation_runs where id = ?",
                        (rs, row) -> runView(rs),
                        id)
                .stream()
                .findFirst();
    }

    @Override
    public List<ReconciliationResultView> results(UUID runId) {
        return jdbc.query(
                "select * from fincore.reconciliation_results where run_id = ? order by created_at, id",
                (rs, row) ->
                        new ReconciliationResultView(
                                rs.getObject("id", UUID.class),
                                rs.getObject("payout_id", UUID.class),
                                rs.getObject("provider_entry_id", UUID.class),
                                rs.getString("result_type"),
                                nullableLong(rs, "internal_amount_minor"),
                                nullableLong(rs, "provider_amount_minor"),
                                rs.getString("internal_currency"),
                                rs.getString("provider_currency"),
                                rs.getString("internal_status"),
                                rs.getString("provider_status")),
                runId);
    }

    @Override
    public List<DiscrepancyView> discrepancies(String status, int limit) {
        if (status == null || status.isBlank())
            return jdbc.query(
                    "select * from fincore.reconciliation_discrepancies order by created_at desc limit ?",
                    (rs, row) -> discrepancyView(rs),
                    limit);
        return jdbc.query(
                "select * from fincore.reconciliation_discrepancies where status = ? order by created_at desc limit ?",
                (rs, row) -> discrepancyView(rs),
                status.toUpperCase(),
                limit);
    }

    @Override
    public DiscrepancyView resolve(UUID id, String status, String actor, String note, Instant now) {
        int updated =
                jdbc.update(
                        """
                update fincore.reconciliation_discrepancies
                set status = ?, assigned_to = ?, resolution_note = ?, resolved_at = ?, version = version + 1
                where id = ? and status in ('OPEN', 'INVESTIGATING')
                """,
                        status,
                        actor,
                        note,
                        Timestamp.from(now),
                        id);
        if (updated != 1) throw new IllegalStateException("discrepancy cannot be resolved");
        return jdbc
                .query(
                        "select * from fincore.reconciliation_discrepancies where id = ?",
                        (rs, row) -> discrepancyView(rs),
                        id)
                .stream()
                .findFirst()
                .orElseThrow();
    }

    @Override
    public long openDiscrepancies() {
        Long count =
                jdbc.queryForObject(
                        "select count(*) from fincore.reconciliation_discrepancies where status in ('OPEN','INVESTIGATING')",
                        Long.class);
        return count == null ? 0 : count;
    }

    private Optional<ProviderReportView> report(UUID id) {
        return jdbc
                .query(
                        "select * from fincore.provider_reports where id = ?",
                        (rs, row) -> reportView(rs),
                        id)
                .stream()
                .findFirst();
    }

    private static ProviderReportView reportView(java.sql.ResultSet rs)
            throws java.sql.SQLException {
        return new ProviderReportView(
                rs.getObject("id", UUID.class),
                rs.getString("provider"),
                rs.getObject("business_date", LocalDate.class),
                rs.getString("file_name"),
                rs.getString("checksum"),
                rs.getString("status"),
                rs.getInt("entry_count"),
                rs.getLong("total_amount_minor"),
                rs.getString("currency"),
                rs.getTimestamp("imported_at").toInstant());
    }

    private static ReconciliationRunView runView(java.sql.ResultSet rs)
            throws java.sql.SQLException {
        return new ReconciliationRunView(
                rs.getObject("id", UUID.class),
                rs.getObject("report_id", UUID.class),
                rs.getString("provider"),
                rs.getObject("business_date", LocalDate.class),
                rs.getTimestamp("cutoff_at").toInstant(),
                rs.getString("status"),
                rs.getInt("matched_count"),
                rs.getInt("discrepancy_count"),
                rs.getLong("total_internal_minor"),
                rs.getLong("total_provider_minor"),
                instant(rs.getTimestamp("started_at")),
                instant(rs.getTimestamp("completed_at")));
    }

    private static DiscrepancyView discrepancyView(java.sql.ResultSet rs)
            throws java.sql.SQLException {
        return new DiscrepancyView(
                rs.getObject("id", UUID.class),
                rs.getObject("run_id", UUID.class),
                rs.getObject("result_id", UUID.class),
                rs.getString("type"),
                rs.getString("severity"),
                rs.getString("status"),
                rs.getString("assigned_to"),
                rs.getString("resolution_note"),
                rs.getTimestamp("created_at").toInstant(),
                instant(rs.getTimestamp("resolved_at")));
    }

    private static Instant instant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }

    private static Long nullableLong(java.sql.ResultSet rs, String column)
            throws java.sql.SQLException {
        long value = rs.getLong(column);
        return rs.wasNull() ? null : value;
    }
}
