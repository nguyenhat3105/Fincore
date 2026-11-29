package com.nguyencongnhat.fincore.outbox.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record OutboxEvent(
        UUID id,
        String aggregateType,
        String aggregateId,
        String eventType,
        String payload,
        String topic,
        String partitionKey,
        OutboxStatus status,
        int retryCount,
        Instant createdAt) {
    public OutboxEvent {
        Objects.requireNonNull(id);
        Objects.requireNonNull(aggregateType);
        Objects.requireNonNull(aggregateId);
        Objects.requireNonNull(eventType);
        Objects.requireNonNull(payload);
        Objects.requireNonNull(topic);
        Objects.requireNonNull(partitionKey);
        Objects.requireNonNull(status);
        Objects.requireNonNull(createdAt);
        if (retryCount < 0) throw new IllegalArgumentException("retry count must not be negative");
    }
}
