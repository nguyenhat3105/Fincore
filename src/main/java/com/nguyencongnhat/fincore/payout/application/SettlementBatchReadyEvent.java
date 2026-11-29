package com.nguyencongnhat.fincore.payout.application;

import java.time.Instant;
import java.util.UUID;

public record SettlementBatchReadyEvent(
        UUID batchId, String batchReference, long totalAmount, String currency, Instant closedAt) {}
