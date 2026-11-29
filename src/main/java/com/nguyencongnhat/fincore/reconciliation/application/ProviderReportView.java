package com.nguyencongnhat.fincore.reconciliation.application;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record ProviderReportView(
        UUID id,
        String provider,
        LocalDate businessDate,
        String fileName,
        String checksum,
        String status,
        int entryCount,
        long totalAmount,
        String currency,
        Instant importedAt) {}
