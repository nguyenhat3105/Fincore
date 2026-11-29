package com.nguyencongnhat.fincore.payout.domain;

import java.time.Instant;
import java.util.Currency;
import java.util.Objects;
import java.util.UUID;

public record PayoutInstruction(
        UUID id,
        UUID settlementBatchId,
        long amountMinor,
        Currency currency,
        PayoutStatus status,
        String provider,
        String idempotencyKey,
        String providerReference,
        int attemptCount,
        Instant nextAttemptAt,
        Instant processingStartedAt,
        String lockedBy,
        String failureCode,
        String failureMessage,
        long version,
        Instant createdAt,
        Instant processedAt) {
    public PayoutInstruction {
        Objects.requireNonNull(id);
        Objects.requireNonNull(settlementBatchId);
        if (amountMinor <= 0) throw new IllegalArgumentException("payout amount must be positive");
        Objects.requireNonNull(currency);
        Objects.requireNonNull(status);
        if (provider == null || provider.isBlank())
            throw new IllegalArgumentException("provider is required");
        if (idempotencyKey == null || idempotencyKey.isBlank())
            throw new IllegalArgumentException("idempotency key is required");
        if (attemptCount < 0 || version < 0)
            throw new IllegalArgumentException("payout counters must not be negative");
        Objects.requireNonNull(createdAt);
        if (status == PayoutStatus.PROCESSING
                && (lockedBy == null || processingStartedAt == null)) {
            throw new IllegalArgumentException("processing payout requires worker ownership");
        }
        if (status == PayoutStatus.SUCCEEDED
                && (providerReference == null || processedAt == null)) {
            throw new IllegalArgumentException("successful payout requires provider confirmation");
        }
    }
}
