package com.nguyencongnhat.fincore.wallet.domain;

import com.nguyencongnhat.fincore.shared.domain.Identifier;
import java.util.Objects;
import java.util.UUID;

public record WalletId(UUID value) implements Identifier<UUID> {
    public WalletId {
        Objects.requireNonNull(value, "wallet id must not be null");
    }

    public static WalletId generate() {
        return new WalletId(UUID.randomUUID());
    }
}
