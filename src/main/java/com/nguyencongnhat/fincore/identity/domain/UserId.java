package com.nguyencongnhat.fincore.identity.domain;

import com.nguyencongnhat.fincore.shared.domain.Identifier;
import java.util.Objects;
import java.util.UUID;

public record UserId(UUID value) implements Identifier<UUID> {
    public UserId {
        Objects.requireNonNull(value, "user id must not be null");
    }

    public static UserId generate() {
        return new UserId(UUID.randomUUID());
    }
}
