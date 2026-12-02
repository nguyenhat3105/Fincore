package com.nguyencongnhat.fincore.webhook.application.port.out;

import com.nguyencongnhat.fincore.webhook.application.*;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface WebhookRepository {
    WebhookSubscriptionView createSubscription(
            UUID ownerId,
            String name,
            String endpoint,
            String secretHash,
            byte[] encryptedSecret,
            byte[] iv,
            Set<String> eventTypes,
            Instant now);

    List<WebhookSubscriptionView> subscriptions(int limit);

    WebhookSubscriptionView changeStatus(UUID id, String status, Instant now);

    int routeEvent(UUID eventId, String eventType, String payload, Instant now);

    List<WebhookDelivery> claimBatch(String workerId, int batchSize, int maxAttempts);

    void markDelivered(WebhookDelivery delivery, int httpStatus, long durationMs, Instant now);

    void markRetry(
            WebhookDelivery delivery,
            Integer httpStatus,
            String error,
            long durationMs,
            Instant nextAttempt,
            Instant now);

    void markFailed(
            WebhookDelivery delivery,
            Integer httpStatus,
            String error,
            long durationMs,
            Instant now);

    int recoverStale(Instant staleBefore, Instant nextAttempt);

    List<WebhookDeliveryView> deliveries(String status, int limit);

    long backlogSize();
}
