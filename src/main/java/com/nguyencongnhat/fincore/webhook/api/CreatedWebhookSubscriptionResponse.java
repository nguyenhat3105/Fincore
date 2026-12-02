package com.nguyencongnhat.fincore.webhook.api;

import com.nguyencongnhat.fincore.webhook.application.WebhookSubscriptionView;

public record CreatedWebhookSubscriptionResponse(
        WebhookSubscriptionView subscription, String secret) {}
