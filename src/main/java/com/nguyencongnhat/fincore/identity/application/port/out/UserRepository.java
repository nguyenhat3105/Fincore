package com.nguyencongnhat.fincore.identity.application.port.out;

import com.nguyencongnhat.fincore.identity.domain.Email;
import com.nguyencongnhat.fincore.identity.domain.User;
import com.nguyencongnhat.fincore.identity.domain.UserId;
import java.util.Optional;

public interface UserRepository {
    boolean existsByEmail(Email email);

    User save(User user);

    Optional<User> findByEmail(Email email);

    Optional<User> findById(UserId id);
}
