package com.nguyencongnhat.fincore.reconciliation.application;

import java.time.Instant;

public record ProviderReportEntryData(
        int lineNumber,
        String providerReference,
        String idempotencyKey,
        long amount,
        String currency,
        String status,
        Instant processedAt,
        String rawPayload) {}
