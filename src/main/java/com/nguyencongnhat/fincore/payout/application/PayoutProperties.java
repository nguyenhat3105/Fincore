package com.nguyencongnhat.fincore.payout.application;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("fincore.payout")
public record PayoutProperties(
        boolean enabled,
        int batchSize,
        Duration pollInterval,
        Duration processingTimeout,
        int maxAttempts,
        Duration initialBackoff,
        Duration maxBackoff,
        String provider) {
    public PayoutProperties {
        if (batchSize < 1 || batchSize > 1000)
            throw new IllegalArgumentException("invalid payout batch size");
        if (maxAttempts < 1) throw new IllegalArgumentException("invalid payout max attempts");
        if (pollInterval.isNegative() || pollInterval.isZero())
            throw new IllegalArgumentException("invalid payout poll interval");
        if (processingTimeout.isNegative() || processingTimeout.isZero())
            throw new IllegalArgumentException("invalid payout processing timeout");
        if (initialBackoff.isNegative() || initialBackoff.isZero())
            throw new IllegalArgumentException("invalid payout initial backoff");
        if (maxBackoff.compareTo(initialBackoff) < 0)
            throw new IllegalArgumentException("invalid payout max backoff");
        if (provider == null || provider.isBlank())
            throw new IllegalArgumentException("payout provider is required");
    }
}
