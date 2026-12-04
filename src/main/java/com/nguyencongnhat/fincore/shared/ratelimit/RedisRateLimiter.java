package com.nguyencongnhat.fincore.shared.ratelimit;

import java.util.List;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;

public final class RedisRateLimiter implements RateLimiter {
    private static final DefaultRedisScript<List> SCRIPT =
            new DefaultRedisScript<>(
                    """
                    local current = redis.call('INCR', KEYS[1])
                    if current == 1 then redis.call('PEXPIRE', KEYS[1], ARGV[2]) end
                    local ttl = redis.call('PTTL', KEYS[1])
                    local allowed = 0
                    if current <= tonumber(ARGV[1]) then allowed = 1 end
                    return {allowed, current, ttl}
                    """,
                    List.class);

    private final StringRedisTemplate redis;
    private final RateLimitProperties properties;

    public RedisRateLimiter(StringRedisTemplate redis, RateLimitProperties properties) {
        this.redis = redis;
        this.properties = properties;
    }

    @Override
    public RateLimitDecision consume(RateLimitPolicy policy, String subject) {
        RateLimitPolicy.Limit limit = policy.limit(properties).orElseThrow();
        String key = properties.keyPrefix() + ":" + policy.metricTag() + ":" + subject;
        List<?> result =
                redis.execute(
                        SCRIPT,
                        List.of(key),
                        Long.toString(limit.requests()),
                        Long.toString(limit.window().toMillis()));
        if (result == null || result.size() != 3) {
            throw new IllegalStateException("Redis returned an invalid rate limit result");
        }
        boolean allowed = number(result.get(0)) == 1;
        long current = number(result.get(1));
        long retryAfter = Math.max(1, (number(result.get(2)) + 999) / 1000);
        return allowed
                ? RateLimitDecision.allowed(
                        limit.requests(), Math.max(0, limit.requests() - current), retryAfter)
                : RateLimitDecision.rejected(limit.requests(), retryAfter);
    }

    private static long number(Object value) {
        return ((Number) value).longValue();
    }
}
