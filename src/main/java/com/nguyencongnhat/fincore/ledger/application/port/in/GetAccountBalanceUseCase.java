package com.nguyencongnhat.fincore.ledger.application.port.in;

import com.nguyencongnhat.fincore.ledger.application.BalanceView;
import java.util.Currency;
import java.util.UUID;

public interface GetAccountBalanceUseCase {
    BalanceView getWalletBalance(UUID walletId, Currency currency);
}
