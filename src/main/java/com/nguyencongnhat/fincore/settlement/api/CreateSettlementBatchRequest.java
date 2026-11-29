package com.nguyencongnhat.fincore.settlement.api;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record CreateSettlementBatchRequest(
        @NotBlank @Pattern(regexp = "[A-Za-z]{3}") String currency,
        @Min(1) @Max(1000) int maxItems) {}
