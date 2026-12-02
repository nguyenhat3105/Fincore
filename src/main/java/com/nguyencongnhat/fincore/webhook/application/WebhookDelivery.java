package com.nguyencongnhat.fincore.webhook.application;

import java.time.Instant;
import java.util.UUID;

public record WebhookDelivery(
        UUID id,
        UUID subscriptionId,
        UUID eventId,
        String eventType,
        String endpointUrl,
        byte[] encryptedSecret,
        byte[] secretIv,
        String payload,
        String status,
        int attemptCount,
        String lockedBy,
        Instant createdAt) {}
