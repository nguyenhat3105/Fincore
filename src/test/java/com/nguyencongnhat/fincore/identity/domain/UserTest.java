package com.nguyencongnhat.fincore.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class UserTest {
    @Test
    void emailIsNormalized() {
        assertThat(new Email("  Customer@Example.COM ").value()).isEqualTo("customer@example.com");
    }

    @Test
    void invalidEmailIsRejected() {
        assertThatThrownBy(() -> new Email("not-an-email"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void registrationCreatesActiveCustomer() {
        User user = User.register(new Email("customer@example.com"), "hash", Instant.EPOCH);

        assertThat(user.status()).isEqualTo(UserStatus.ACTIVE);
        assertThat(user.roles()).containsExactly(UserRole.CUSTOMER);
        assertThat(user.canAuthenticate()).isTrue();
    }
}
