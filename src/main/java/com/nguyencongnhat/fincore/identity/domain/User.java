package com.nguyencongnhat.fincore.identity.domain;

import com.nguyencongnhat.fincore.shared.domain.AggregateRoot;
import java.time.Instant;
import java.util.Objects;
import java.util.Set;

public record User(
        UserId id,
        Email email,
        String passwordHash,
        UserStatus status,
        Set<UserRole> roles,
        long version,
        Instant createdAt,
        Instant updatedAt)
        implements AggregateRoot<UserId> {

    public User {
        Objects.requireNonNull(id, "user id must not be null");
        Objects.requireNonNull(email, "email must not be null");
        if (passwordHash == null || passwordHash.isBlank()) {
            throw new IllegalArgumentException("password hash must not be blank");
        }
        Objects.requireNonNull(status, "user status must not be null");
        roles = Set.copyOf(roles);
        if (roles.isEmpty()) {
            throw new IllegalArgumentException("user must have at least one role");
        }
        if (version < 0) {
            throw new IllegalArgumentException("version must not be negative");
        }
        Objects.requireNonNull(createdAt, "created time must not be null");
        Objects.requireNonNull(updatedAt, "updated time must not be null");
    }

    public static User register(Email email, String passwordHash, Instant now) {
        return new User(
                UserId.generate(),
                email,
                passwordHash,
                UserStatus.ACTIVE,
                Set.of(UserRole.CUSTOMER),
                0,
                now,
                now);
    }

    public boolean canAuthenticate() {
        return status == UserStatus.ACTIVE;
    }
}
