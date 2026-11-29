package com.nguyencongnhat.fincore.settlement.application;

import java.time.Instant;
import java.util.UUID;

public record SettlementItemView(
        UUID id,
        UUID transferId,
        UUID batchId,
        UUID sourceWalletId,
        UUID destinationWalletId,
        long amount,
        String currency,
        String status,
        Instant occurredAt) {}
