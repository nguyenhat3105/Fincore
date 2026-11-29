package com.nguyencongnhat.fincore.reconciliation.api;

import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;

public record CreateReconciliationRunRequest(@NotNull UUID reportId, @NotNull Instant cutoffAt) {}
