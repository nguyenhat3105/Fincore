package com.nguyencongnhat.fincore.ledger.domain;

import java.time.Instant;
import java.util.Currency;
import java.util.Objects;
import java.util.UUID;

public record Posting(
        UUID id,
        LedgerAccountId accountId,
        PostingDirection direction,
        long amountMinor,
        Currency currency,
        Instant createdAt) {
    public Posting {
        Objects.requireNonNull(id);
        Objects.requireNonNull(accountId);
        Objects.requireNonNull(direction);
        Objects.requireNonNull(currency);
        Objects.requireNonNull(createdAt);
        if (amountMinor <= 0) {
            throw new IllegalArgumentException("posting amount must be positive");
        }
    }

    public static Posting create(
            LedgerAccount account, PostingDirection direction, long amountMinor, Instant now) {
        return new Posting(
                UUID.randomUUID(), account.id(), direction, amountMinor, account.currency(), now);
    }
}
