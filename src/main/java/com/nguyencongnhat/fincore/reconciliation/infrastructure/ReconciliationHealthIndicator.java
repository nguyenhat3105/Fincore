package com.nguyencongnhat.fincore.reconciliation.infrastructure;

import com.nguyencongnhat.fincore.reconciliation.application.port.out.ReconciliationRepository;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

@Component("reconciliation")
class ReconciliationHealthIndicator implements HealthIndicator {
    private final ReconciliationRepository repository;

    ReconciliationHealthIndicator(ReconciliationRepository repository) {
        this.repository = repository;
    }

    @Override
    public Health health() {
        return Health.up().withDetail("openDiscrepancies", repository.openDiscrepancies()).build();
    }
}
