package com.nguyencongnhat.fincore.wallet.domain;

import com.nguyencongnhat.fincore.shared.domain.AggregateRoot;
import java.time.Instant;
import java.util.Currency;
import java.util.Objects;
import java.util.UUID;

public record Wallet(
        WalletId id,
        UUID ownerId,
        Currency currency,
        WalletStatus status,
        long version,
        Instant createdAt,
        Instant updatedAt)
        implements AggregateRoot<WalletId> {
    public Wallet {
        Objects.requireNonNull(id, "wallet id must not be null");
        Objects.requireNonNull(ownerId, "wallet owner must not be null");
        Objects.requireNonNull(currency, "wallet currency must not be null");
        Objects.requireNonNull(status, "wallet status must not be null");
        if (version < 0) {
            throw new IllegalArgumentException("wallet version must not be negative");
        }
        Objects.requireNonNull(createdAt, "created time must not be null");
        Objects.requireNonNull(updatedAt, "updated time must not be null");
    }

    public static Wallet create(UUID ownerId, Currency currency, Instant now) {
        return new Wallet(WalletId.generate(), ownerId, currency, WalletStatus.ACTIVE, 0, now, now);
    }
}
