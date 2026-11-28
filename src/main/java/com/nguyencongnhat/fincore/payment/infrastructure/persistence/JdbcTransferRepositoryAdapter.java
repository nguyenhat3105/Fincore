package com.nguyencongnhat.fincore.payment.infrastructure.persistence;

import com.nguyencongnhat.fincore.payment.application.port.out.TransferRepository;
import com.nguyencongnhat.fincore.payment.domain.Transfer;
import com.nguyencongnhat.fincore.payment.domain.TransferId;
import com.nguyencongnhat.fincore.payment.domain.TransferStatus;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.Currency;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
class JdbcTransferRepositoryAdapter implements TransferRepository {
    private final JdbcTemplate jdbc;

    JdbcTransferRepositoryAdapter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Transfer> findByRequesterAndIdempotencyKey(UUID requestedBy, String key) {
        return jdbc
                .query(
                        """
                        select * from fincore.transfers
                        where requested_by = ? and idempotency_key = ?
                        """,
                        MAPPER,
                        requestedBy,
                        key)
                .stream()
                .findFirst();
    }

    @Override
    public Optional<Transfer> findById(UUID id) {
        return jdbc.query("select * from fincore.transfers where id = ?", MAPPER, id).stream()
                .findFirst();
    }

    @Override
    public Transfer insert(Transfer transfer) {
        jdbc.update(
                """
                insert into fincore.transfers
                    (id, requested_by, source_wallet_id, destination_wallet_id, amount_minor,
                     currency, status, idempotency_key, request_fingerprint, version, created_at)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                transfer.id().value(),
                transfer.requestedBy(),
                transfer.sourceWalletId(),
                transfer.destinationWalletId(),
                transfer.amountMinor(),
                transfer.currency().getCurrencyCode(),
                transfer.status().name(),
                transfer.idempotencyKey(),
                transfer.requestFingerprint(),
                transfer.version(),
                Timestamp.from(transfer.createdAt()));
        return transfer;
    }

    @Override
    public Transfer complete(Transfer transfer) {
        int updated =
                jdbc.update(
                        """
                        update fincore.transfers
                        set status = 'COMPLETED', journal_entry_id = ?, completed_at = ?,
                            version = version + 1
                        where id = ? and status = 'PENDING' and version = ?
                        """,
                        transfer.journalEntryId(),
                        Timestamp.from(transfer.completedAt()),
                        transfer.id().value(),
                        transfer.version());
        if (updated != 1) throw new IllegalStateException("transfer completion conflict");
        return new Transfer(
                transfer.id(),
                transfer.requestedBy(),
                transfer.sourceWalletId(),
                transfer.destinationWalletId(),
                transfer.amountMinor(),
                transfer.currency(),
                transfer.status(),
                transfer.idempotencyKey(),
                transfer.requestFingerprint(),
                transfer.journalEntryId(),
                transfer.failureCode(),
                transfer.version() + 1,
                transfer.createdAt(),
                transfer.completedAt());
    }

    @Override
    public List<Transfer> findRecentByRequester(UUID requestedBy, int limit) {
        return jdbc.query(
                """
                select * from fincore.transfers
                where requested_by = ?
                order by created_at desc, id desc
                limit ?
                """,
                MAPPER,
                requestedBy,
                limit);
    }

    private static final RowMapper<Transfer> MAPPER = JdbcTransferRepositoryAdapter::map;

    private static Transfer map(ResultSet result, int row) throws SQLException {
        Timestamp completed = result.getTimestamp("completed_at");
        return new Transfer(
                new TransferId(result.getObject("id", UUID.class)),
                result.getObject("requested_by", UUID.class),
                result.getObject("source_wallet_id", UUID.class),
                result.getObject("destination_wallet_id", UUID.class),
                result.getLong("amount_minor"),
                Currency.getInstance(result.getString("currency")),
                TransferStatus.valueOf(result.getString("status")),
                result.getString("idempotency_key"),
                result.getString("request_fingerprint"),
                result.getObject("journal_entry_id", UUID.class),
                result.getString("failure_code"),
                result.getLong("version"),
                result.getTimestamp("created_at").toInstant(),
                completed == null ? null : completed.toInstant());
    }
}
