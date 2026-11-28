package com.nguyencongnhat.fincore.payment.domain;

import java.time.Instant;
import java.util.Currency;
import java.util.Objects;
import java.util.UUID;

public record Transfer(
        TransferId id,
        UUID requestedBy,
        UUID sourceWalletId,
        UUID destinationWalletId,
        long amountMinor,
        Currency currency,
        TransferStatus status,
        String idempotencyKey,
        String requestFingerprint,
        UUID journalEntryId,
        String failureCode,
        long version,
        Instant createdAt,
        Instant completedAt) {
    public Transfer {
        Objects.requireNonNull(id);
        Objects.requireNonNull(requestedBy);
        Objects.requireNonNull(sourceWalletId);
        Objects.requireNonNull(destinationWalletId);
        if (sourceWalletId.equals(destinationWalletId)) {
            throw new IllegalArgumentException("source and destination wallets must differ");
        }
        if (amountMinor <= 0)
            throw new IllegalArgumentException("transfer amount must be positive");
        Objects.requireNonNull(currency);
        Objects.requireNonNull(status);
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new IllegalArgumentException("idempotency key must not be blank");
        }
        if (requestFingerprint == null || requestFingerprint.length() != 64) {
            throw new IllegalArgumentException("request fingerprint must be SHA-256");
        }
        if (version < 0) throw new IllegalArgumentException("version must not be negative");
        Objects.requireNonNull(createdAt);
        if (status == TransferStatus.COMPLETED && (journalEntryId == null || completedAt == null)) {
            throw new IllegalArgumentException(
                    "completed transfer requires journal and completion time");
        }
    }

    public static Transfer pending(
            UUID requestedBy,
            UUID sourceWalletId,
            UUID destinationWalletId,
            long amountMinor,
            Currency currency,
            String idempotencyKey,
            String requestFingerprint,
            Instant now) {
        return new Transfer(
                TransferId.generate(),
                requestedBy,
                sourceWalletId,
                destinationWalletId,
                amountMinor,
                currency,
                TransferStatus.PENDING,
                idempotencyKey,
                requestFingerprint,
                null,
                null,
                0,
                now,
                null);
    }

    public Transfer complete(UUID journalId, Instant now) {
        return new Transfer(
                id,
                requestedBy,
                sourceWalletId,
                destinationWalletId,
                amountMinor,
                currency,
                TransferStatus.COMPLETED,
                idempotencyKey,
                requestFingerprint,
                journalId,
                null,
                version,
                createdAt,
                now);
    }
}
