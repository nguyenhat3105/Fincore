package com.nguyencongnhat.fincore.wallet.api;

import jakarta.validation.constraints.Positive;

public record TestDepositRequest(@Positive long amount, String currency) {}
