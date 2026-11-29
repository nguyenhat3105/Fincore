package com.nguyencongnhat.fincore.settlement.application;

import java.time.Instant;
import java.util.UUID;

public record TransferCompletedEvent(
        UUID transferId,
        UUID sourceWalletId,
        UUID destinationWalletId,
        long amount,
        String currency,
        Instant completedAt) {}
