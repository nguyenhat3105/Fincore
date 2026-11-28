package com.nguyencongnhat.fincore.wallet.application.port.in;

import com.nguyencongnhat.fincore.wallet.application.WalletView;
import com.nguyencongnhat.fincore.wallet.domain.Wallet;
import java.util.List;
import java.util.UUID;

public interface GetWalletUseCase {
    Wallet getOwnedWallet(UUID walletId, UUID ownerId);

    Wallet getWallet(UUID walletId);

    List<WalletView> list(UUID ownerId);
}
