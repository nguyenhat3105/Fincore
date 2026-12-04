package com.nguyencongnhat.fincore.shared.ratelimit;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("fincore.rate-limit")
public record RateLimitProperties(
        boolean enabled,
        String keyPrefix,
        boolean trustForwardedFor,
        RateLimitPolicy.Limit login,
        RateLimitPolicy.Limit register,
        RateLimitPolicy.Limit transfer,
        RateLimitPolicy.Limit testDeposit,
        RateLimitPolicy.Limit admin,
        RateLimitPolicy.Limit authenticatedRead) {
    public RateLimitProperties {
        if (keyPrefix == null || keyPrefix.isBlank()) {
            throw new IllegalArgumentException("rate limit key prefix is required");
        }
    }
}
