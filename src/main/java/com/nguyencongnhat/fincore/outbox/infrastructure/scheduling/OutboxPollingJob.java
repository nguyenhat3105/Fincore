package com.nguyencongnhat.fincore.outbox.infrastructure.scheduling;

import com.nguyencongnhat.fincore.outbox.application.OutboxPublisher;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "fincore.outbox", name = "enabled", havingValue = "true")
class OutboxPollingJob {
    private final OutboxPublisher publisher;
    private final AtomicBoolean running = new AtomicBoolean();

    OutboxPollingJob(OutboxPublisher publisher) {
        this.publisher = publisher;
    }

    @Scheduled(fixedDelayString = "${fincore.outbox.poll-interval:PT1S}")
    void poll() {
        if (!running.compareAndSet(false, true)) return;
        try {
            publisher.recoverStale();
            publisher.publishBatch();
        } finally {
            running.set(false);
        }
    }
}
