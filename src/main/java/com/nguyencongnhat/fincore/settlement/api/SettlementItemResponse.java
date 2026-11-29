package com.nguyencongnhat.fincore.settlement.api;

import java.time.Instant;
import java.util.UUID;

public record SettlementItemResponse(
        UUID id,
        UUID transferId,
        UUID batchId,
        UUID sourceWalletId,
        UUID destinationWalletId,
        long amount,
        String currency,
        String status,
        Instant occurredAt) {}
