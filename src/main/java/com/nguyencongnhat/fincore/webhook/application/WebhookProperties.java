package com.nguyencongnhat.fincore.webhook.application;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("fincore.webhook")
public record WebhookProperties(
        boolean enabled,
        int batchSize,
        Duration pollInterval,
        Duration processingTimeout,
        int maxAttempts,
        Duration connectTimeout,
        Duration requestTimeout,
        Duration initialBackoff,
        Duration maxBackoff,
        boolean allowPrivateAddresses,
        String encryptionKey) {
    public WebhookProperties {
        if (batchSize < 1 || maxAttempts < 1)
            throw new IllegalArgumentException("invalid webhook worker limits");
        if (pollInterval.isZero()
                || processingTimeout.isZero()
                || connectTimeout.isZero()
                || requestTimeout.isZero()
                || initialBackoff.isZero())
            throw new IllegalArgumentException("invalid webhook duration");
        if (maxBackoff.compareTo(initialBackoff) < 0)
            throw new IllegalArgumentException("invalid webhook backoff");
        if (encryptionKey == null || encryptionKey.length() < 32)
            throw new IllegalArgumentException(
                    "webhook encryption key must contain at least 32 characters");
    }
}
