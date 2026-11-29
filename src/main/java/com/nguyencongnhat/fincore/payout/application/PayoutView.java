package com.nguyencongnhat.fincore.payout.application;

import java.time.Instant;
import java.util.UUID;

public record PayoutView(
        UUID id,
        UUID settlementBatchId,
        long amount,
        String currency,
        String status,
        String provider,
        String providerReference,
        int attemptCount,
        Instant nextAttemptAt,
        String failureCode,
        String failureMessage,
        Instant createdAt,
        Instant processedAt) {}
