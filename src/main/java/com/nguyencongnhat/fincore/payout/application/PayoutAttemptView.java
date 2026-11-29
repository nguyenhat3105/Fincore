package com.nguyencongnhat.fincore.payout.application;

import java.time.Instant;
import java.util.UUID;

public record PayoutAttemptView(
        UUID id,
        int attemptNumber,
        String workerId,
        String result,
        String responseCode,
        String providerReference,
        String errorMessage,
        Instant startedAt,
        Instant completedAt) {}
