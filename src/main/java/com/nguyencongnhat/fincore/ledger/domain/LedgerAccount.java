package com.nguyencongnhat.fincore.ledger.domain;

import java.time.Instant;
import java.util.Currency;
import java.util.Objects;
import java.util.UUID;

public record LedgerAccount(
        LedgerAccountId id,
        String accountCode,
        AccountType accountType,
        NormalBalance normalBalance,
        String ownerType,
        UUID ownerId,
        Currency currency,
        String status,
        Instant createdAt) {
    public LedgerAccount {
        Objects.requireNonNull(id);
        Objects.requireNonNull(accountCode);
        Objects.requireNonNull(accountType);
        Objects.requireNonNull(normalBalance);
        Objects.requireNonNull(ownerType);
        Objects.requireNonNull(currency);
        Objects.requireNonNull(status);
        Objects.requireNonNull(createdAt);
    }

    public static LedgerAccount forWallet(UUID walletId, Currency currency, Instant now) {
        return new LedgerAccount(
                LedgerAccountId.generate(),
                "WALLET:" + walletId + ":" + currency.getCurrencyCode(),
                AccountType.LIABILITY,
                NormalBalance.CREDIT,
                "WALLET",
                walletId,
                currency,
                "ACTIVE",
                now);
    }
}
