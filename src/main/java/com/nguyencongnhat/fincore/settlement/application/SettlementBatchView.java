package com.nguyencongnhat.fincore.settlement.application;

import java.time.Instant;
import java.util.UUID;

public record SettlementBatchView(
        UUID id,
        String batchReference,
        String currency,
        String status,
        int itemCount,
        long totalAmount,
        Instant createdAt,
        Instant closedAt) {}
