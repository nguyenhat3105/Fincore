package com.nguyencongnhat.fincore.settlement.domain;

import java.time.Instant;
import java.util.Currency;
import java.util.Objects;
import java.util.UUID;

public record SettlementItem(
        UUID id,
        UUID transferId,
        UUID batchId,
        UUID sourceWalletId,
        UUID destinationWalletId,
        long amountMinor,
        Currency currency,
        SettlementItemStatus status,
        Instant occurredAt,
        Instant createdAt) {
    public SettlementItem {
        Objects.requireNonNull(id);
        Objects.requireNonNull(transferId);
        Objects.requireNonNull(sourceWalletId);
        Objects.requireNonNull(destinationWalletId);
        if (amountMinor <= 0)
            throw new IllegalArgumentException("settlement amount must be positive");
        Objects.requireNonNull(currency);
        Objects.requireNonNull(status);
        Objects.requireNonNull(occurredAt);
        Objects.requireNonNull(createdAt);
        if ((status == SettlementItemStatus.PENDING) != (batchId == null)) {
            throw new IllegalArgumentException("settlement item assignment is inconsistent");
        }
    }

    public static SettlementItem pending(
            UUID transferId,
            UUID sourceWalletId,
            UUID destinationWalletId,
            long amountMinor,
            Currency currency,
            Instant occurredAt,
            Instant createdAt) {
        return new SettlementItem(
                UUID.randomUUID(),
                transferId,
                null,
                sourceWalletId,
                destinationWalletId,
                amountMinor,
                currency,
                SettlementItemStatus.PENDING,
                occurredAt,
                createdAt);
    }
}
