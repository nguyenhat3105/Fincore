package com.nguyencongnhat.fincore.webhook.application.port.in;

import com.nguyencongnhat.fincore.webhook.application.*;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface WebhookUseCase {
    CreatedWebhookSubscription create(
            UUID ownerId, String name, String endpointUrl, Set<String> eventTypes);

    List<WebhookSubscriptionView> subscriptions(int limit);

    WebhookSubscriptionView pause(UUID id);

    WebhookSubscriptionView resume(UUID id);

    List<WebhookDeliveryView> deliveries(String status, int limit);
}
