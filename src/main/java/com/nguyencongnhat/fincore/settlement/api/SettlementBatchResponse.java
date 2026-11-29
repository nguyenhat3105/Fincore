package com.nguyencongnhat.fincore.settlement.api;

import java.time.Instant;
import java.util.UUID;

public record SettlementBatchResponse(
        UUID id,
        String batchReference,
        String currency,
        String status,
        int itemCount,
        long totalAmount,
        Instant createdAt,
        Instant closedAt) {}
