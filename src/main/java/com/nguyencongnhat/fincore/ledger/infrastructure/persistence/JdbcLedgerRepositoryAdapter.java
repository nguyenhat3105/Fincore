package com.nguyencongnhat.fincore.ledger.infrastructure.persistence;

import com.nguyencongnhat.fincore.ledger.application.port.out.LedgerRepository;
import com.nguyencongnhat.fincore.ledger.domain.AccountType;
import com.nguyencongnhat.fincore.ledger.domain.JournalEntry;
import com.nguyencongnhat.fincore.ledger.domain.JournalEntryId;
import com.nguyencongnhat.fincore.ledger.domain.LedgerAccount;
import com.nguyencongnhat.fincore.ledger.domain.LedgerAccountId;
import com.nguyencongnhat.fincore.ledger.domain.NormalBalance;
import com.nguyencongnhat.fincore.ledger.domain.Posting;
import com.nguyencongnhat.fincore.ledger.domain.PostingDirection;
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

@Repository
class JdbcLedgerRepositoryAdapter implements LedgerRepository {
    private final JdbcTemplate jdbc;

    JdbcLedgerRepositoryAdapter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public LedgerAccount saveAccount(LedgerAccount account) {
        jdbc.update(
                """
                insert into fincore.ledger_accounts
                    (id, account_code, account_type, normal_balance, owner_type, owner_id,
                     currency, status, created_at)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                account.id().value(),
                account.accountCode(),
                account.accountType().name(),
                account.normalBalance().name(),
                account.ownerType(),
                account.ownerId(),
                account.currency().getCurrencyCode(),
                account.status(),
                Timestamp.from(account.createdAt()));
        return account;
    }

    @Override
    public Optional<LedgerAccount> findWalletAccount(UUID walletId, Currency currency) {
        return jdbc
                .query(
                        """
                        select * from fincore.ledger_accounts
                        where owner_type = 'WALLET' and owner_id = ? and currency = ?
                        """,
                        ACCOUNT_MAPPER,
                        walletId,
                        currency.getCurrencyCode())
                .stream()
                .findFirst();
    }

    @Override
    public Optional<LedgerAccount> findPlatformClearingAccount(Currency currency) {
        return jdbc
                .query(
                        """
                        select * from fincore.ledger_accounts
                        where owner_type = 'PLATFORM' and account_code = ?
                        """,
                        ACCOUNT_MAPPER,
                        "FINCORE:CASH_CLEARING:" + currency.getCurrencyCode())
                .stream()
                .findFirst();
    }

    @Override
    public Optional<JournalEntry> findJournalByIdempotencyKey(String idempotencyKey) {
        List<JournalEntry> entries =
                jdbc.query(
                        "select * from fincore.journal_entries where idempotency_key = ?",
                        (result, row) -> mapJournal(result),
                        idempotencyKey);
        if (entries.isEmpty()) return Optional.empty();
        JournalEntry entry = entries.getFirst();
        List<Posting> postings =
                jdbc.query(
                        """
                        select p.*, a.currency from fincore.ledger_postings p
                        join fincore.ledger_accounts a on a.id = p.account_id
                        where p.journal_entry_id = ? order by p.created_at, p.id
                        """,
                        JdbcLedgerRepositoryAdapter::mapPosting,
                        entry.id().value());
        return Optional.of(
                new JournalEntry(
                        entry.id(),
                        entry.referenceType(),
                        entry.referenceId(),
                        entry.idempotencyKey(),
                        entry.description(),
                        entry.currency(),
                        postings,
                        entry.postedAt(),
                        entry.createdAt()));
    }

    @Override
    public JournalEntry saveJournal(JournalEntry journal) {
        jdbc.update(
                """
                insert into fincore.journal_entries
                    (id, reference_type, reference_id, idempotency_key, description,
                     currency, status, posted_at, created_at)
                values (?, ?, ?, ?, ?, ?, 'POSTED', ?, ?)
                """,
                journal.id().value(),
                journal.referenceType(),
                journal.referenceId(),
                journal.idempotencyKey(),
                journal.description(),
                journal.currency().getCurrencyCode(),
                Timestamp.from(journal.postedAt()),
                Timestamp.from(journal.createdAt()));
        for (Posting posting : journal.postings()) {
            jdbc.update(
                    """
                    insert into fincore.ledger_postings
                        (id, journal_entry_id, account_id, direction, amount_minor, created_at)
                    values (?, ?, ?, ?, ?, ?)
                    """,
                    posting.id(),
                    journal.id().value(),
                    posting.accountId().value(),
                    posting.direction().name(),
                    posting.amountMinor(),
                    Timestamp.from(posting.createdAt()));
        }
        return journal;
    }

    @Override
    public long calculateBalance(LedgerAccount account) {
        Long balance =
                jdbc.queryForObject(
                        """
                        select coalesce(sum(case
                            when direction = ? then amount_minor
                            else -amount_minor end), 0)
                        from fincore.ledger_postings where account_id = ?
                        """,
                        Long.class,
                        account.normalBalance().name(),
                        account.id().value());
        return balance == null ? 0 : balance;
    }

    @Override
    public List<LedgerAccount> lockWalletAccounts(
            UUID firstWalletId, UUID secondWalletId, Currency currency) {
        return jdbc.query(
                """
                select * from fincore.ledger_accounts
                where owner_type = 'WALLET' and owner_id in (?, ?) and currency = ?
                order by id for update
                """,
                ACCOUNT_MAPPER,
                firstWalletId,
                secondWalletId,
                currency.getCurrencyCode());
    }

    private static final RowMapper<LedgerAccount> ACCOUNT_MAPPER =
            JdbcLedgerRepositoryAdapter::mapAccount;

    private static LedgerAccount mapAccount(ResultSet result, int row) throws SQLException {
        return new LedgerAccount(
                new LedgerAccountId(result.getObject("id", UUID.class)),
                result.getString("account_code"),
                AccountType.valueOf(result.getString("account_type")),
                NormalBalance.valueOf(result.getString("normal_balance")),
                result.getString("owner_type"),
                result.getObject("owner_id", UUID.class),
                Currency.getInstance(result.getString("currency")),
                result.getString("status"),
                result.getTimestamp("created_at").toInstant());
    }

    private static JournalEntry mapJournal(ResultSet result) throws SQLException {
        Instant posted = result.getTimestamp("posted_at").toInstant();
        return new JournalEntry(
                new JournalEntryId(result.getObject("id", UUID.class)),
                result.getString("reference_type"),
                result.getString("reference_id"),
                result.getString("idempotency_key"),
                result.getString("description"),
                Currency.getInstance(result.getString("currency")),
                List.of(
                        new Posting(
                                UUID.randomUUID(),
                                new LedgerAccountId(UUID.randomUUID()),
                                PostingDirection.DEBIT,
                                1,
                                Currency.getInstance(result.getString("currency")),
                                posted),
                        new Posting(
                                UUID.randomUUID(),
                                new LedgerAccountId(UUID.randomUUID()),
                                PostingDirection.CREDIT,
                                1,
                                Currency.getInstance(result.getString("currency")),
                                posted)),
                posted,
                result.getTimestamp("created_at").toInstant());
    }

    private static Posting mapPosting(ResultSet result, int row) throws SQLException {
        return new Posting(
                result.getObject("id", UUID.class),
                new LedgerAccountId(result.getObject("account_id", UUID.class)),
                PostingDirection.valueOf(result.getString("direction")),
                result.getLong("amount_minor"),
                Currency.getInstance(result.getString("currency")),
                result.getTimestamp("created_at").toInstant());
    }
}
