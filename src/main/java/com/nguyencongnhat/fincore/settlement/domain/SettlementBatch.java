package com.nguyencongnhat.fincore.settlement.domain;

import java.time.Instant;
import java.util.Currency;
import java.util.Objects;
import java.util.UUID;

public record SettlementBatch(
        UUID id,
        String batchReference,
        Currency currency,
        SettlementBatchStatus status,
        int itemCount,
        long totalAmountMinor,
        long version,
        Instant createdAt,
        Instant closedAt) {
    public SettlementBatch {
        Objects.requireNonNull(id);
        if (batchReference == null || batchReference.isBlank()) {
            throw new IllegalArgumentException("batch reference must not be blank");
        }
        Objects.requireNonNull(currency);
        Objects.requireNonNull(status);
        if (itemCount < 0 || totalAmountMinor < 0 || version < 0) {
            throw new IllegalArgumentException("batch counters must not be negative");
        }
        Objects.requireNonNull(createdAt);
        if (status == SettlementBatchStatus.OPEN && closedAt != null) {
            throw new IllegalArgumentException("open batch cannot have a close time");
        }
        if (status == SettlementBatchStatus.READY_FOR_PAYOUT
                && (closedAt == null || itemCount == 0)) {
            throw new IllegalArgumentException("ready batch must be non-empty and closed");
        }
    }

    public void requireAccepts(SettlementItem item) {
        if (status != SettlementBatchStatus.OPEN) {
            throw new IllegalStateException("settlement batch is already closed");
        }
        if (!currency.equals(item.currency())) {
            throw new IllegalArgumentException("settlement item currency does not match batch");
        }
    }
}
