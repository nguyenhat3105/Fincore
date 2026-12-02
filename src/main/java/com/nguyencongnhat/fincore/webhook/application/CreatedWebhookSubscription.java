package com.nguyencongnhat.fincore.webhook.application;

public record CreatedWebhookSubscription(WebhookSubscriptionView subscription, String secret) {}
