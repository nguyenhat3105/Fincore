package com.nguyencongnhat.fincore.wallet.application.port.in;

import com.nguyencongnhat.fincore.wallet.application.WalletView;
import java.util.UUID;

public interface CreateWalletUseCase {
    WalletView create(UUID ownerId, String currencyCode);
}
