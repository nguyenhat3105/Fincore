package com.nguyencongnhat.fincore.identity.application.port.out;

import com.nguyencongnhat.fincore.identity.domain.User;

public interface TokenIssuer {
    IssuedToken issue(User user);

    record IssuedToken(String value, long expiresInSeconds) {}
}
