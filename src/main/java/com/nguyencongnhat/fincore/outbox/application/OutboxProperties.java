package com.nguyencongnhat.fincore.outbox.application;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("fincore.outbox")
public record OutboxProperties(
        boolean enabled,
        int batchSize,
        Duration pollInterval,
        int maxAttempts,
        Duration processingTimeout,
        Duration initialBackoff,
        Duration maxBackoff) {
    public OutboxProperties {
        if (batchSize < 1 || batchSize > 500)
            throw new IllegalArgumentException("invalid outbox batch size");
        if (maxAttempts < 1) throw new IllegalArgumentException("invalid outbox max attempts");
        if (pollInterval == null || pollInterval.isNegative() || pollInterval.isZero())
            throw new IllegalArgumentException("invalid outbox poll interval");
        if (processingTimeout == null
                || processingTimeout.isNegative()
                || processingTimeout.isZero())
            throw new IllegalArgumentException("invalid outbox processing timeout");
        if (initialBackoff == null || initialBackoff.isNegative() || initialBackoff.isZero())
            throw new IllegalArgumentException("invalid outbox initial backoff");
        if (maxBackoff == null || maxBackoff.compareTo(initialBackoff) < 0)
            throw new IllegalArgumentException("invalid outbox max backoff");
    }
}
