package com.nguyencongnhat.fincore.wallet.api;

import java.time.Instant;
import java.util.UUID;

public record BalanceResponse(UUID walletId, long amount, String currency, Instant asOf) {}
