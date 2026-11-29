package com.nguyencongnhat.fincore.payout.api;

import java.time.Instant;
import java.util.UUID;

public record PayoutResponse(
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
