package com.nguyencongnhat.fincore.payout.infrastructure.persistence;

import com.nguyencongnhat.fincore.payout.application.PayoutAttemptView;
import com.nguyencongnhat.fincore.payout.application.PayoutNotFoundException;
import com.nguyencongnhat.fincore.payout.application.port.out.PayoutRepository;
import com.nguyencongnhat.fincore.payout.domain.PayoutInstruction;
import com.nguyencongnhat.fincore.payout.domain.PayoutStatus;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
class JdbcPayoutRepositoryAdapter implements PayoutRepository {
    private final JdbcTemplate jdbc;

    JdbcPayoutRepositoryAdapter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean insertIfAbsent(
            UUID batchId, long amount, String currency, String provider, Instant now) {
        return jdbc.update(
                        """
                        insert into fincore.payout_instructions
                            (id, settlement_batch_id, amount_minor, currency, status, provider,
                             idempotency_key, created_at)
                        values (?, ?, ?, ?, 'CREATED', ?, ?, ?)
                        on conflict (settlement_batch_id) do nothing
                        """,
                        UUID.randomUUID(),
                        batchId,
                        amount,
                        currency,
                        provider,
                        "settlement-payout:" + batchId,
                        Timestamp.from(now))
                == 1;
    }

    @Override
    @Transactional
    public List<PayoutInstruction> claimBatch(String workerId, int batchSize, int maxAttempts) {
        List<PayoutInstruction> claimed =
                jdbc.query(
                        """
                with claimable as (
                    select id from fincore.payout_instructions
                    where status in ('CREATED', 'RETRY_SCHEDULED')
                      and attempt_count < ?
                      and coalesce(next_attempt_at, created_at) <= current_timestamp
                    order by coalesce(next_attempt_at, created_at), created_at, id
                    for update skip locked limit ?
                )
                update fincore.payout_instructions payout
                set status = 'PROCESSING', locked_by = ?, processing_started_at = current_timestamp,
                    next_attempt_at = null, attempt_count = attempt_count + 1,
                    failure_code = null, failure_message = null, version = version + 1
                from claimable where payout.id = claimable.id
                returning payout.*
                """,
                        MAPPER,
                        maxAttempts,
                        batchSize,
                        workerId);
        for (PayoutInstruction payout : claimed) {
            jdbc.update(
                    """
                    insert into fincore.payout_attempts
                        (id, payout_instruction_id, attempt_number, worker_id, result, started_at)
                    values (?, ?, ?, ?, 'STARTED', ?)
                    """,
                    UUID.randomUUID(),
                    payout.id(),
                    payout.attemptCount(),
                    workerId,
                    Timestamp.from(payout.processingStartedAt()));
            jdbc.update(
                    """
                    update fincore.settlement_batches set status = 'PROCESSING', version = version + 1
                    where id = ? and status = 'READY_FOR_PAYOUT'
                    """,
                    payout.settlementBatchId());
        }
        return claimed;
    }

    @Override
    public void markSucceeded(PayoutInstruction payout, String reference, Instant now) {
        requireOwnedUpdate(
                jdbc.update(
                        """
                update fincore.payout_instructions
                set status = 'SUCCEEDED', provider_reference = ?, processed_at = ?, locked_by = null,
                    processing_started_at = null, version = version + 1
                where id = ? and status = 'PROCESSING' and locked_by = ?
                """,
                        reference,
                        Timestamp.from(now),
                        payout.id(),
                        payout.lockedBy()));
        completeAttempt(payout, "SUCCEEDED", "OK", reference, null, now);
        int batchUpdated =
                jdbc.update(
                        """
                update fincore.settlement_batches
                set status = 'SETTLED', settled_at = ?, failure_code = null, version = version + 1
                where id = ? and status = 'PROCESSING'
                """,
                        Timestamp.from(now),
                        payout.settlementBatchId());
        if (batchUpdated != 1)
            throw new IllegalStateException("settlement batch completion conflict");
    }

    @Override
    public void markRetry(
            PayoutInstruction payout,
            Instant nextAttempt,
            String code,
            String message,
            Instant now) {
        requireOwnedUpdate(
                jdbc.update(
                        """
                update fincore.payout_instructions
                set status = 'RETRY_SCHEDULED', next_attempt_at = ?, failure_code = ?,
                    failure_message = ?, locked_by = null, processing_started_at = null, version = version + 1
                where id = ? and status = 'PROCESSING' and locked_by = ?
                """,
                        Timestamp.from(nextAttempt),
                        code,
                        safe(message),
                        payout.id(),
                        payout.lockedBy()));
        completeAttempt(payout, "RETRYABLE_FAILURE", code, null, message, now);
        jdbc.update(
                "update fincore.settlement_batches set status = 'READY_FOR_PAYOUT', version = version + 1 where id = ? and status = 'PROCESSING'",
                payout.settlementBatchId());
    }

    @Override
    public void markFailed(PayoutInstruction payout, String code, String message, Instant now) {
        requireOwnedUpdate(
                jdbc.update(
                        """
                update fincore.payout_instructions
                set status = 'FAILED', failure_code = ?, failure_message = ?, processed_at = ?,
                    locked_by = null, processing_started_at = null, version = version + 1
                where id = ? and status = 'PROCESSING' and locked_by = ?
                """,
                        code,
                        safe(message),
                        Timestamp.from(now),
                        payout.id(),
                        payout.lockedBy()));
        completeAttempt(payout, "PERMANENT_FAILURE", code, null, message, now);
        int updated =
                jdbc.update(
                        """
                update fincore.settlement_batches
                set status = 'FAILED', failure_code = ?, version = version + 1
                where id = ? and status = 'PROCESSING'
                """,
                        code,
                        payout.settlementBatchId());
        if (updated != 1) throw new IllegalStateException("settlement batch failure conflict");
    }

    @Override
    @Transactional
    public int recoverStale(Instant staleBefore, Instant nextAttempt) {
        List<UUID> ids =
                jdbc.queryForList(
                        """
                select id from fincore.payout_instructions
                where status = 'PROCESSING' and processing_started_at < ?
                for update skip locked
                """,
                        UUID.class,
                        Timestamp.from(staleBefore));
        for (UUID id : ids) {
            PayoutInstruction payout = find(id).orElseThrow();
            jdbc.update(
                    """
                    update fincore.payout_attempts set result = 'RETRYABLE_FAILURE',
                        response_code = 'STALE_WORKER', error_message = 'stale worker recovered',
                        completed_at = current_timestamp
                    where payout_instruction_id = ? and attempt_number = ? and result = 'STARTED'
                    """,
                    id,
                    payout.attemptCount());
            jdbc.update(
                    """
                    update fincore.payout_instructions set status = 'RETRY_SCHEDULED',
                        next_attempt_at = ?, locked_by = null, processing_started_at = null,
                        failure_code = 'STALE_WORKER', failure_message = 'stale worker recovered',
                        version = version + 1 where id = ? and status = 'PROCESSING'
                    """,
                    Timestamp.from(nextAttempt),
                    id);
            jdbc.update(
                    "update fincore.settlement_batches set status = 'READY_FOR_PAYOUT', version = version + 1 where id = ? and status = 'PROCESSING'",
                    payout.settlementBatchId());
        }
        return ids.size();
    }

    @Override
    public Optional<PayoutInstruction> find(UUID id) {
        return jdbc
                .query("select * from fincore.payout_instructions where id = ?", MAPPER, id)
                .stream()
                .findFirst();
    }

    @Override
    public List<PayoutInstruction> findRecent(int limit) {
        return jdbc.query(
                "select * from fincore.payout_instructions order by created_at desc, id desc limit ?",
                MAPPER,
                limit);
    }

    @Override
    public List<PayoutAttemptView> findAttempts(UUID payoutId) {
        return jdbc.query(
                """
                select * from fincore.payout_attempts
                where payout_instruction_id = ? order by attempt_number
                """,
                (rs, row) ->
                        new PayoutAttemptView(
                                rs.getObject("id", UUID.class),
                                rs.getInt("attempt_number"),
                                rs.getString("worker_id"),
                                rs.getString("result"),
                                rs.getString("response_code"),
                                rs.getString("provider_reference"),
                                rs.getString("error_message"),
                                rs.getTimestamp("started_at").toInstant(),
                                instant(rs.getTimestamp("completed_at"))),
                payoutId);
    }

    @Override
    public void retryFailed(UUID payoutId, Instant now) {
        PayoutInstruction payout = find(payoutId).orElseThrow(PayoutNotFoundException::new);
        int updated =
                jdbc.update(
                        """
                update fincore.payout_instructions set status = 'RETRY_SCHEDULED', next_attempt_at = ?,
                    processed_at = null, failure_code = null, failure_message = null, version = version + 1
                where id = ? and status = 'FAILED'
                """,
                        Timestamp.from(now),
                        payoutId);
        if (updated != 1) throw new IllegalStateException("only failed payouts can be retried");
        jdbc.update(
                "update fincore.settlement_batches set status = 'READY_FOR_PAYOUT', failure_code = null, version = version + 1 where id = ? and status = 'FAILED'",
                payout.settlementBatchId());
    }

    @Override
    public long backlogSize() {
        Long count =
                jdbc.queryForObject(
                        "select count(*) from fincore.payout_instructions where status in ('CREATED','RETRY_SCHEDULED')",
                        Long.class);
        return count == null ? 0 : count;
    }

    private void completeAttempt(
            PayoutInstruction payout,
            String result,
            String code,
            String reference,
            String message,
            Instant now) {
        jdbc.update(
                """
                update fincore.payout_attempts set result = ?, response_code = ?, provider_reference = ?,
                    error_message = ?, completed_at = ?
                where payout_instruction_id = ? and attempt_number = ? and result = 'STARTED'
                """,
                result,
                code,
                reference,
                safe(message),
                Timestamp.from(now),
                payout.id(),
                payout.attemptCount());
    }

    private static void requireOwnedUpdate(int updated) {
        if (updated != 1) throw new IllegalStateException("payout processing ownership was lost");
    }

    private static String safe(String value) {
        return value == null ? null : value.substring(0, Math.min(500, value.length()));
    }

    private static Instant instant(Timestamp value) {
        return value == null ? null : value.toInstant();
    }

    private static final RowMapper<PayoutInstruction> MAPPER = JdbcPayoutRepositoryAdapter::map;

    private static PayoutInstruction map(ResultSet rs, int row) throws SQLException {
        return new PayoutInstruction(
                rs.getObject("id", UUID.class),
                rs.getObject("settlement_batch_id", UUID.class),
                rs.getLong("amount_minor"),
                Currency.getInstance(rs.getString("currency")),
                PayoutStatus.valueOf(rs.getString("status")),
                rs.getString("provider"),
                rs.getString("idempotency_key"),
                rs.getString("provider_reference"),
                rs.getInt("attempt_count"),
                instant(rs.getTimestamp("next_attempt_at")),
                instant(rs.getTimestamp("processing_started_at")),
                rs.getString("locked_by"),
                rs.getString("failure_code"),
                rs.getString("failure_message"),
                rs.getLong("version"),
                rs.getTimestamp("created_at").toInstant(),
                instant(rs.getTimestamp("processed_at")));
    }
}
