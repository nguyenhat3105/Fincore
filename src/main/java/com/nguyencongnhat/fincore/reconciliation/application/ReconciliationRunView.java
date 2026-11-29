package com.nguyencongnhat.fincore.reconciliation.application;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record ReconciliationRunView(
        UUID id,
        UUID reportId,
        String provider,
        LocalDate businessDate,
        Instant cutoffAt,
        String status,
        int matchedCount,
        int discrepancyCount,
        long totalInternal,
        long totalProvider,
        Instant startedAt,
        Instant completedAt) {}
