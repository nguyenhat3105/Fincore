package com.nguyencongnhat.fincore.wallet.infrastructure.persistence;

import com.nguyencongnhat.fincore.wallet.application.port.out.WalletRepository;
import com.nguyencongnhat.fincore.wallet.domain.Wallet;
import com.nguyencongnhat.fincore.wallet.domain.WalletId;
import com.nguyencongnhat.fincore.wallet.domain.WalletStatus;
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
class JdbcWalletRepositoryAdapter implements WalletRepository {
    private final JdbcTemplate jdbc;

    JdbcWalletRepositoryAdapter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean existsByOwnerAndCurrency(UUID ownerId, Currency currency) {
        Integer count =
                jdbc.queryForObject(
                        "select count(*) from fincore.wallets where owner_id = ? and currency = ?",
                        Integer.class,
                        ownerId,
                        currency.getCurrencyCode());
        return count != null && count > 0;
    }

    @Override
    public Wallet save(Wallet wallet) {
        jdbc.update(
                """
                insert into fincore.wallets
                    (id, owner_id, currency, status, version, created_at, updated_at)
                values (?, ?, ?, ?, ?, ?, ?)
                """,
                wallet.id().value(),
                wallet.ownerId(),
                wallet.currency().getCurrencyCode(),
                wallet.status().name(),
                wallet.version(),
                Timestamp.from(wallet.createdAt()),
                Timestamp.from(wallet.updatedAt()));
        return wallet;
    }

    @Override
    public Optional<Wallet> findById(UUID id) {
        return jdbc.query("select * from fincore.wallets where id = ?", MAPPER, id).stream()
                .findFirst();
    }

    @Override
    public List<Wallet> findAllByOwnerId(UUID ownerId) {
        return jdbc.query(
                "select * from fincore.wallets where owner_id = ? order by created_at",
                MAPPER,
                ownerId);
    }

    private static final RowMapper<Wallet> MAPPER = JdbcWalletRepositoryAdapter::map;

    private static Wallet map(ResultSet result, int rowNumber) throws SQLException {
        return new Wallet(
                new WalletId(result.getObject("id", UUID.class)),
                result.getObject("owner_id", UUID.class),
                Currency.getInstance(result.getString("currency")),
                WalletStatus.valueOf(result.getString("status")),
                result.getLong("version"),
                result.getTimestamp("created_at").toInstant(),
                result.getTimestamp("updated_at").toInstant());
    }
}
