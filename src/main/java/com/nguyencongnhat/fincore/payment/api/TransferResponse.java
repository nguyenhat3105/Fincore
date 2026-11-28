package com.nguyencongnhat.fincore.payment.api;

import java.time.Instant;
import java.util.UUID;

public record TransferResponse(
        UUID id,
        UUID sourceWalletId,
        UUID destinationWalletId,
        long amount,
        String currency,
        String status,
        UUID journalEntryId,
        Instant createdAt,
        Instant completedAt) {}
