package com.nguyencongnhat.fincore.wallet.application.port.out;

import com.nguyencongnhat.fincore.wallet.domain.Wallet;
import java.util.Currency;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WalletRepository {
    boolean existsByOwnerAndCurrency(UUID ownerId, Currency currency);

    Wallet save(Wallet wallet);

    Optional<Wallet> findById(UUID id);

    List<Wallet> findAllByOwnerId(UUID ownerId);
}
