package com.nguyencongnhat.fincore.outbox.application.port.out;

import com.nguyencongnhat.fincore.outbox.domain.OutboxEvent;

public interface IntegrationEventPublisher {
    void publish(OutboxEvent event);
}
