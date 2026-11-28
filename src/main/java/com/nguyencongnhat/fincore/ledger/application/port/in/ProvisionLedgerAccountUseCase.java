package com.nguyencongnhat.fincore.ledger.application.port.in;

import java.util.Currency;
import java.util.UUID;

public interface ProvisionLedgerAccountUseCase {
    void provisionWalletAccount(UUID walletId, Currency currency);
}
