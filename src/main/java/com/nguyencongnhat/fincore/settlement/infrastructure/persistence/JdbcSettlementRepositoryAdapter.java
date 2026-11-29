package com.nguyencongnhat.fincore.settlement.infrastructure.persistence;

import com.nguyencongnhat.fincore.settlement.application.SettlementBatchNotFoundException;
import com.nguyencongnhat.fincore.settlement.application.port.out.SettlementRepository;
import com.nguyencongnhat.fincore.settlement.domain.SettlementBatch;
import com.nguyencongnhat.fincore.settlement.domain.SettlementBatchStatus;
import com.nguyencongnhat.fincore.settlement.domain.SettlementItem;
import com.nguyencongnhat.fincore.settlement.domain.SettlementItemStatus;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
class JdbcSettlementRepositoryAdapter implements SettlementRepository {
    private final JdbcTemplate jdbc;

    JdbcSettlementRepositoryAdapter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean insertItemIfAbsent(SettlementItem item) {
        try {
            return jdbc.update(
                            """
                            insert into fincore.settlement_items
                                (id, transfer_id, source_wallet_id, destination_wallet_id,
                                 amount_minor, currency, status, occurred_at, created_at)
                            values (?, ?, ?, ?, ?, ?, 'PENDING', ?, ?)
                            on conflict (transfer_id) do nothing
                            """,
                            item.id(),
                            item.transferId(),
                            item.sourceWalletId(),
                            item.destinationWalletId(),
                            item.amountMinor(),
                            item.currency().getCurrencyCode(),
                            Timestamp.from(item.occurredAt()),
                            Timestamp.from(item.createdAt()))
                    == 1;
        } catch (DuplicateKeyException exception) {
            return false;
        }
    }

    @Override
    public SettlementBatch createOpenBatch(
            UUID id, String reference, Currency currency, Instant now) {
        jdbc.update(
                """
                insert into fincore.settlement_batches
                    (id, batch_reference, currency, status, item_count,
                     total_amount_minor, version, created_at)
                values (?, ?, ?, 'OPEN', 0, 0, 0, ?)
                """,
                id,
                reference,
                currency.getCurrencyCode(),
                Timestamp.from(now));
        return findBatch(id).orElseThrow();
    }

    @Override
    public SettlementBatch claimPendingItems(UUID batchId, Currency currency, int maxItems) {
        jdbc.update(
                """
                with candidates as (
                    select id
                    from fincore.settlement_items
                    where status = 'PENDING' and batch_id is null and currency = ?
                    order by occurred_at, created_at, id
                    limit ?
                    for update skip locked
                ), claimed as (
                    update fincore.settlement_items item
                    set batch_id = ?, status = 'BATCHED'
                    from candidates
                    where item.id = candidates.id
                    returning item.amount_minor
                )
                update fincore.settlement_batches batch
                set item_count = summary.item_count,
                    total_amount_minor = summary.total_amount,
                    version = version + 1
                from (
                    select count(*)::integer item_count,
                           coalesce(sum(amount_minor), 0)::bigint total_amount
                    from claimed
                ) summary
                where batch.id = ? and batch.status = 'OPEN'
                """,
                currency.getCurrencyCode(),
                maxItems,
                batchId,
                batchId);
        return findBatch(batchId).orElseThrow(SettlementBatchNotFoundException::new);
    }

    @Override
    public SettlementBatch close(UUID batchId, Instant now) {
        SettlementBatch batch =
                jdbc
                        .query(
                                "select * from fincore.settlement_batches where id = ? for update",
                                BATCH_MAPPER,
                                batchId)
                        .stream()
                        .findFirst()
                        .orElseThrow(SettlementBatchNotFoundException::new);
        if (batch.status() != SettlementBatchStatus.OPEN) {
            throw new IllegalStateException("settlement batch is already closed");
        }
        if (batch.itemCount() == 0) throw new IllegalStateException("settlement batch is empty");
        Totals totals =
                jdbc.queryForObject(
                        """
                        select count(*)::integer item_count,
                               coalesce(sum(amount_minor), 0)::bigint total_amount
                        from fincore.settlement_items
                        where batch_id = ? and status = 'BATCHED'
                        """,
                        (result, row) -> new Totals(result.getInt(1), result.getLong(2)),
                        batchId);
        if (totals == null
                || totals.itemCount() != batch.itemCount()
                || totals.totalAmount() != batch.totalAmountMinor()) {
            throw new IllegalStateException("settlement batch totals are inconsistent");
        }
        int updated =
                jdbc.update(
                        """
                        update fincore.settlement_batches
                        set status = 'READY_FOR_PAYOUT', closed_at = ?, version = version + 1
                        where id = ? and status = 'OPEN' and version = ?
                        """,
                        Timestamp.from(now),
                        batchId,
                        batch.version());
        if (updated != 1) throw new IllegalStateException("settlement batch close conflict");
        return findBatch(batchId).orElseThrow();
    }

    @Override
    public Optional<SettlementBatch> findBatch(UUID batchId) {
        return jdbc
                .query(
                        "select * from fincore.settlement_batches where id = ?",
                        BATCH_MAPPER,
                        batchId)
                .stream()
                .findFirst();
    }

    @Override
    public List<SettlementBatch> findRecentBatches(int limit) {
        return jdbc.query(
                """
                select * from fincore.settlement_batches
                order by created_at desc, id desc limit ?
                """,
                BATCH_MAPPER,
                limit);
    }

    @Override
    public List<SettlementItem> findItems(UUID batchId) {
        return jdbc.query(
                """
                select * from fincore.settlement_items
                where batch_id = ? order by occurred_at, id
                """,
                ITEM_MAPPER,
                batchId);
    }

    @Override
    public long countPendingItems() {
        Long count =
                jdbc.queryForObject(
                        "select count(*) from fincore.settlement_items where status = 'PENDING' and batch_id is null",
                        Long.class);
        return count == null ? 0 : count;
    }

    private static final RowMapper<SettlementBatch> BATCH_MAPPER =
            JdbcSettlementRepositoryAdapter::mapBatch;
    private static final RowMapper<SettlementItem> ITEM_MAPPER =
            JdbcSettlementRepositoryAdapter::mapItem;

    private static SettlementBatch mapBatch(ResultSet result, int row) throws SQLException {
        Timestamp closed = result.getTimestamp("closed_at");
        return new SettlementBatch(
                result.getObject("id", UUID.class),
                result.getString("batch_reference"),
                Currency.getInstance(result.getString("currency")),
                SettlementBatchStatus.valueOf(result.getString("status")),
                result.getInt("item_count"),
                result.getLong("total_amount_minor"),
                result.getLong("version"),
                result.getTimestamp("created_at").toInstant(),
                closed == null ? null : closed.toInstant());
    }

    private static SettlementItem mapItem(ResultSet result, int row) throws SQLException {
        return new SettlementItem(
                result.getObject("id", UUID.class),
                result.getObject("transfer_id", UUID.class),
                result.getObject("batch_id", UUID.class),
                result.getObject("source_wallet_id", UUID.class),
                result.getObject("destination_wallet_id", UUID.class),
                result.getLong("amount_minor"),
                Currency.getInstance(result.getString("currency")),
                SettlementItemStatus.valueOf(result.getString("status")),
                result.getTimestamp("occurred_at").toInstant(),
                result.getTimestamp("created_at").toInstant());
    }

    private record Totals(int itemCount, long totalAmount) {}
}
