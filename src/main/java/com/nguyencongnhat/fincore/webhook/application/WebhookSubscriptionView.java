package com.nguyencongnhat.fincore.webhook.application;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

public record WebhookSubscriptionView(
        UUID id,
        UUID ownerId,
        String name,
        String endpointUrl,
        Set<String> eventTypes,
        String status,
        Instant createdAt,
        Instant updatedAt) {}
