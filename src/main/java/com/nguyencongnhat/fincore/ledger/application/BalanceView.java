package com.nguyencongnhat.fincore.ledger.application;

import java.time.Instant;
import java.util.UUID;

public record BalanceView(UUID walletId, long amount, String currency, Instant asOf) {}
