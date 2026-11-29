package com.nguyencongnhat.fincore.outbox.infrastructure.persistence;

import com.nguyencongnhat.fincore.outbox.application.port.out.OutboxRepository;
import com.nguyencongnhat.fincore.outbox.domain.OutboxEvent;
import com.nguyencongnhat.fincore.outbox.domain.OutboxStatus;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
class JdbcOutboxRepositoryAdapter implements OutboxRepository {
    private final JdbcTemplate jdbc;

    JdbcOutboxRepositoryAdapter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public List<OutboxEvent> claimBatch(String workerId, int batchSize, int maxAttempts) {
        return jdbc.query(
                """
                with claimable as (
                    select id from fincore.outbox_events
                    where status in ('PENDING', 'FAILED')
                      and retry_count < ?
                      and coalesce(next_attempt_at, created_at) <= current_timestamp
                    order by created_at
                    for update skip locked
                    limit ?
                )
                update fincore.outbox_events event
                set status = 'PROCESSING', processing_started_at = current_timestamp,
                    locked_by = ?, last_error = null, version = version + 1
                from claimable
                where event.id = claimable.id
                returning event.*
                """,
                MAPPER,
                maxAttempts,
                batchSize,
                workerId);
    }

    @Override
    @Transactional
    public void markPublished(UUID eventId, String workerId, Instant publishedAt) {
        int updated =
                jdbc.update(
                        """
                        update fincore.outbox_events
                        set status = 'PUBLISHED', published_at = ?, locked_by = null,
                            processing_started_at = null, next_attempt_at = null, version = version + 1
                        where id = ? and status = 'PROCESSING' and locked_by = ?
                        """,
                        Timestamp.from(publishedAt),
                        eventId,
                        workerId);
        if (updated != 1) throw new IllegalStateException("outbox publish ownership was lost");
    }

    @Override
    @Transactional
    public void markFailed(
            UUID eventId, String workerId, int retryCount, Instant nextAttempt, String error) {
        int updated =
                jdbc.update(
                        """
                        update fincore.outbox_events
                        set status = 'FAILED', retry_count = ?, next_attempt_at = ?,
                            last_error = ?, locked_by = null, processing_started_at = null,
                            version = version + 1
                        where id = ? and status = 'PROCESSING' and locked_by = ?
                        """,
                        retryCount,
                        Timestamp.from(nextAttempt),
                        error,
                        eventId,
                        workerId);
        if (updated != 1) throw new IllegalStateException("outbox failure ownership was lost");
    }

    @Override
    @Transactional
    public int recoverStale(Instant staleBefore) {
        return jdbc.update(
                """
                update fincore.outbox_events
                set status = 'FAILED', retry_count = retry_count + 1,
                    next_attempt_at = current_timestamp, last_error = 'stale processing claim recovered',
                    locked_by = null, processing_started_at = null, version = version + 1
                where status = 'PROCESSING' and processing_started_at < ?
                """,
                Timestamp.from(staleBefore));
    }

    @Override
    public long backlogSize() {
        Long count =
                jdbc.queryForObject(
                        "select count(*) from fincore.outbox_events where status in ('PENDING', 'FAILED')",
                        Long.class);
        return count == null ? 0 : count;
    }

    private static final RowMapper<OutboxEvent> MAPPER = JdbcOutboxRepositoryAdapter::map;

    private static OutboxEvent map(ResultSet result, int row) throws SQLException {
        return new OutboxEvent(
                result.getObject("id", UUID.class),
                result.getString("aggregate_type"),
                result.getString("aggregate_id"),
                result.getString("event_type"),
                result.getString("payload"),
                result.getString("topic"),
                result.getString("partition_key"),
                OutboxStatus.valueOf(result.getString("status")),
                result.getInt("retry_count"),
                result.getTimestamp("created_at").toInstant());
    }
}
