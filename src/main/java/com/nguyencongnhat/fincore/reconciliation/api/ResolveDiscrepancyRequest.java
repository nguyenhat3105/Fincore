package com.nguyencongnhat.fincore.reconciliation.api;

import jakarta.validation.constraints.NotBlank;

public record ResolveDiscrepancyRequest(@NotBlank String note) {}
