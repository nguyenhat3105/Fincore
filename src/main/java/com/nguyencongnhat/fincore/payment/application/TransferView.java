package com.nguyencongnhat.fincore.payment.application;

import java.time.Instant;
import java.util.UUID;

public record TransferView(
        UUID id,
        UUID sourceWalletId,
        UUID destinationWalletId,
        long amount,
        String currency,
        String status,
        UUID journalEntryId,
        Instant createdAt,
        Instant completedAt) {}
