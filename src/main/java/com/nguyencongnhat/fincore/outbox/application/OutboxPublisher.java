package com.nguyencongnhat.fincore.outbox.application;

import com.nguyencongnhat.fincore.outbox.application.port.out.IntegrationEventPublisher;
import com.nguyencongnhat.fincore.outbox.application.port.out.OutboxRepository;
import com.nguyencongnhat.fincore.outbox.domain.OutboxEvent;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class OutboxPublisher {
    private final OutboxRepository repository;
    private final IntegrationEventPublisher publisher;
    private final OutboxProperties properties;
    private final Clock clock;
    private final String workerId = UUID.randomUUID().toString();
    private final Counter publishedCounter;
    private final Counter failedCounter;
    private final Counter recoveredCounter;

    public OutboxPublisher(
            OutboxRepository repository,
            IntegrationEventPublisher publisher,
            OutboxProperties properties,
            Clock clock,
            MeterRegistry registry) {
        this.repository = repository;
        this.publisher = publisher;
        this.properties = properties;
        this.clock = clock;
        this.publishedCounter = registry.counter("fincore.outbox.published");
        this.failedCounter = registry.counter("fincore.outbox.failed");
        this.recoveredCounter = registry.counter("fincore.outbox.recovered");
        registry.gauge("fincore.outbox.backlog", repository, OutboxRepository::backlogSize);
    }

    public int publishBatch() {
        List<OutboxEvent> events =
                repository.claimBatch(workerId, properties.batchSize(), properties.maxAttempts());
        for (OutboxEvent event : events) {
            try {
                publisher.publish(event);
                repository.markPublished(event.id(), workerId, Instant.now(clock));
                publishedCounter.increment();
            } catch (RuntimeException exception) {
                int nextRetry = event.retryCount() + 1;
                repository.markFailed(
                        event.id(),
                        workerId,
                        nextRetry,
                        Instant.now(clock).plus(backoff(nextRetry)),
                        safeMessage(exception));
                failedCounter.increment();
            }
        }
        return events.size();
    }

    public int recoverStale() {
        int recovered =
                repository.recoverStale(Instant.now(clock).minus(properties.processingTimeout()));
        recoveredCounter.increment(recovered);
        return recovered;
    }

    private Duration backoff(int retryCount) {
        long multiplier = 1L << Math.min(Math.max(retryCount - 1, 0), 20);
        Duration calculated = properties.initialBackoff().multipliedBy(multiplier);
        return calculated.compareTo(properties.maxBackoff()) > 0
                ? properties.maxBackoff()
                : calculated;
    }

    private static String safeMessage(RuntimeException exception) {
        String message =
                exception.getMessage() == null
                        ? exception.getClass().getSimpleName()
                        : exception.getMessage();
        return message.substring(0, Math.min(message.length(), 1000));
    }
}
