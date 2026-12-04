package com.nguyencongnhat.fincore.shared.ratelimit;

import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import java.util.Optional;

public enum RateLimitPolicy {
    LOGIN(true),
    REGISTER(true),
    TRANSFER(false),
    TEST_DEPOSIT(false),
    ADMIN(false),
    AUTHENTICATED_READ(false);

    private final boolean failClosed;

    RateLimitPolicy(boolean failClosed) {
        this.failClosed = failClosed;
    }

    public boolean failClosed() {
        return failClosed;
    }

    public String metricTag() {
        return name().toLowerCase();
    }

    public Optional<Limit> limit(RateLimitProperties properties) {
        return Optional.of(
                switch (this) {
                    case LOGIN -> properties.login();
                    case REGISTER -> properties.register();
                    case TRANSFER -> properties.transfer();
                    case TEST_DEPOSIT -> properties.testDeposit();
                    case ADMIN -> properties.admin();
                    case AUTHENTICATED_READ -> properties.authenticatedRead();
                });
    }

    public static Optional<RateLimitPolicy> resolve(HttpServletRequest request) {
        String method = request.getMethod();
        String path = request.getRequestURI();
        if ("POST".equals(method) && "/api/v1/auth/login".equals(path)) return Optional.of(LOGIN);
        if ("POST".equals(method) && "/api/v1/auth/register".equals(path))
            return Optional.of(REGISTER);
        if ("POST".equals(method) && "/api/v1/transfers".equals(path)) return Optional.of(TRANSFER);
        if ("POST".equals(method) && path.matches("/api/v1/wallets/[^/]+/test-deposits"))
            return Optional.of(TEST_DEPOSIT);
        if (path.startsWith("/api/v1/admin/")) return Optional.of(ADMIN);
        if (path.startsWith("/api/v1/") && !path.startsWith("/api/v1/auth/"))
            return Optional.of(AUTHENTICATED_READ);
        return Optional.empty();
    }

    public record Limit(long requests, Duration window) {
        public Limit {
            if (requests < 1 || window == null || window.isZero() || window.isNegative()) {
                throw new IllegalArgumentException(
                        "rate limit requests and window must be positive");
            }
        }
    }
}
