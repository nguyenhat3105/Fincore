package com.nguyencongnhat.fincore.outbox.infrastructure;

import com.nguyencongnhat.fincore.outbox.application.port.out.OutboxRepository;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

@Component("outbox")
class OutboxHealthIndicator implements HealthIndicator {
    private final OutboxRepository repository;

    OutboxHealthIndicator(OutboxRepository repository) {
        this.repository = repository;
    }

    @Override
    public Health health() {
        try {
            return Health.up().withDetail("backlog", repository.backlogSize()).build();
        } catch (RuntimeException exception) {
            return Health.down(exception).build();
        }
    }
}
