package com.nguyencongnhat.fincore.ledger.domain;

import com.nguyencongnhat.fincore.shared.domain.Identifier;
import java.util.Objects;
import java.util.UUID;

public record LedgerAccountId(UUID value) implements Identifier<UUID> {
    public LedgerAccountId {
        Objects.requireNonNull(value, "ledger account id must not be null");
    }

    public static LedgerAccountId generate() {
        return new LedgerAccountId(UUID.randomUUID());
    }
}
