package com.nguyencongnhat.fincore.webhook.application;

import java.time.Instant;
import java.util.UUID;

public record WebhookDeliveryView(
        UUID id,
        UUID subscriptionId,
        UUID eventId,
        String eventType,
        String status,
        int attemptCount,
        Integer lastHttpStatus,
        String lastError,
        Instant deliveredAt,
        Instant createdAt) {}
