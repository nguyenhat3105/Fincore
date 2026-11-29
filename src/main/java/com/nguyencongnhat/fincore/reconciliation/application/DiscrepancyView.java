package com.nguyencongnhat.fincore.reconciliation.application;

import java.time.Instant;
import java.util.UUID;

public record DiscrepancyView(
        UUID id,
        UUID runId,
        UUID resultId,
        String type,
        String severity,
        String status,
        String assignedTo,
        String resolutionNote,
        Instant createdAt,
        Instant resolvedAt) {}
