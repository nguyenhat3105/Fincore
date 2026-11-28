package com.nguyencongnhat.fincore.ledger.application.port.out;

import com.nguyencongnhat.fincore.ledger.domain.JournalEntry;
import com.nguyencongnhat.fincore.ledger.domain.LedgerAccount;
import java.util.Currency;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LedgerRepository {
    LedgerAccount saveAccount(LedgerAccount account);

    Optional<LedgerAccount> findWalletAccount(UUID walletId, Currency currency);

    Optional<LedgerAccount> findPlatformClearingAccount(Currency currency);

    Optional<JournalEntry> findJournalByIdempotencyKey(String idempotencyKey);

    JournalEntry saveJournal(JournalEntry journalEntry);

    long calculateBalance(LedgerAccount account);

    List<LedgerAccount> lockWalletAccounts(
            UUID firstWalletId, UUID secondWalletId, Currency currency);
}
