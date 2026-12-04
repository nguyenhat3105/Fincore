package com.nguyencongnhat.fincore.shared.ratelimit;

public record RateLimitDecision(
        boolean allowed, long limit, long remaining, long retryAfterSeconds) {
    public static RateLimitDecision allowed(long limit, long remaining, long retryAfterSeconds) {
        return new RateLimitDecision(true, limit, remaining, retryAfterSeconds);
    }

    public static RateLimitDecision rejected(long limit, long retryAfterSeconds) {
        return new RateLimitDecision(false, limit, 0, retryAfterSeconds);
    }
}
