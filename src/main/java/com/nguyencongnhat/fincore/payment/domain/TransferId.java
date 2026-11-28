package com.nguyencongnhat.fincore.payment.domain;

import com.nguyencongnhat.fincore.shared.domain.Identifier;
import java.util.Objects;
import java.util.UUID;

public record TransferId(UUID value) implements Identifier<UUID> {
    public TransferId {
        Objects.requireNonNull(value, "transfer id must not be null");
    }

    public static TransferId generate() {
        return new TransferId(UUID.randomUUID());
    }
}
