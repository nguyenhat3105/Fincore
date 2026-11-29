package com.nguyencongnhat.fincore.outbox.infrastructure;

import com.nguyencongnhat.fincore.outbox.application.port.out.OutboxRepository;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

@Component("outbox")
class OutboxHealthIndicator implements HealthIndicator {
    private final OutboxRepository repository;

    OutboxHealthIndicator(OutboxRepository repository) {
        this.repository = repository;
    }

    @Override
    public Health health() {
        return Health.up().withDetail("backlog", repository.backlogSize()).build();
    }
}
