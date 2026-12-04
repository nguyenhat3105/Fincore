package com.nguyencongnhat.fincore.shared.ratelimit;

public interface RateLimiter {
    RateLimitDecision consume(RateLimitPolicy policy, String subject);
}
