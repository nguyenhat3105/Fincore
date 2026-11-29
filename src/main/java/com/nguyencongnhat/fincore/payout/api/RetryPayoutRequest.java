package com.nguyencongnhat.fincore.payout.api;

import jakarta.validation.constraints.NotBlank;

public record RetryPayoutRequest(@NotBlank String reason) {}
