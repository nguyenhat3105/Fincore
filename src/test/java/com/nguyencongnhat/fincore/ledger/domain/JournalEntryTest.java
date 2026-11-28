package com.nguyencongnhat.fincore.ledger.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class JournalEntryTest {
    private static final Currency VND = Currency.getInstance("VND");
    private static final Instant NOW = Instant.EPOCH;
    private static final LedgerAccount DEBIT_ACCOUNT =
            account(AccountType.ASSET, NormalBalance.DEBIT);
    private static final LedgerAccount CREDIT_ACCOUNT =
            account(AccountType.LIABILITY, NormalBalance.CREDIT);

    @Test
    void balancedJournalIsAccepted() {
        JournalEntry journal =
                journal(
                        Posting.create(DEBIT_ACCOUNT, PostingDirection.DEBIT, 100_000, NOW),
                        Posting.create(CREDIT_ACCOUNT, PostingDirection.CREDIT, 100_000, NOW));

        assertThat(journal.postings()).hasSize(2);
    }

    @Test
    void unbalancedJournalIsRejected() {
        assertThatThrownBy(
                        () ->
                                journal(
                                        Posting.create(
                                                DEBIT_ACCOUNT,
                                                PostingDirection.DEBIT,
                                                100_000,
                                                NOW),
                                        Posting.create(
                                                CREDIT_ACCOUNT,
                                                PostingDirection.CREDIT,
                                                99_999,
                                                NOW)))
                .isInstanceOf(UnbalancedJournalException.class);
    }

    @Test
    void nonPositivePostingIsRejected() {
        assertThatThrownBy(() -> Posting.create(DEBIT_ACCOUNT, PostingDirection.DEBIT, 0, NOW))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static JournalEntry journal(Posting debit, Posting credit) {
        return new JournalEntry(
                JournalEntryId.generate(),
                "TEST",
                "reference",
                UUID.randomUUID().toString(),
                "test journal",
                VND,
                List.of(debit, credit),
                NOW,
                NOW);
    }

    private static LedgerAccount account(AccountType type, NormalBalance normalBalance) {
        return new LedgerAccount(
                LedgerAccountId.generate(),
                UUID.randomUUID().toString(),
                type,
                normalBalance,
                "WALLET",
                UUID.randomUUID(),
                VND,
                "ACTIVE",
                NOW);
    }
}
