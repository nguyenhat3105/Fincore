package com.nguyencongnhat.fincore.ledger.application.port.in;

import com.nguyencongnhat.fincore.ledger.application.JournalView;
import java.util.Currency;
import java.util.UUID;

public interface PostTestDepositUseCase {
    JournalView deposit(UUID walletId, Currency currency, long amount, String idempotencyKey);
}
