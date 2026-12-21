package com.nguyencongnhat.fincore.webhook.infrastructure;

import com.nguyencongnhat.fincore.webhook.application.port.out.WebhookRepository;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

@Component("webhookDelivery")
class WebhookHealthIndicator implements HealthIndicator {
    private final WebhookRepository repository;

    WebhookHealthIndicator(WebhookRepository repository) {
        this.repository = repository;
    }

    @Override
    public Health health() {
        return Health.up().withDetail("backlog", repository.backlogSize()).build();
    }
}
