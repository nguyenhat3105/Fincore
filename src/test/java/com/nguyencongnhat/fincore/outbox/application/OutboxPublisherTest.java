package com.nguyencongnhat.fincore.outbox.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nguyencongnhat.fincore.outbox.application.port.out.IntegrationEventPublisher;
import com.nguyencongnhat.fincore.outbox.application.port.out.OutboxRepository;
import com.nguyencongnhat.fincore.outbox.domain.OutboxEvent;
import com.nguyencongnhat.fincore.outbox.domain.OutboxStatus;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class OutboxPublisherTest {
    @Test
    void failedPublishIsRetriedWithExponentialBackoff() {
        OutboxRepository repository = mock(OutboxRepository.class);
        IntegrationEventPublisher eventPublisher = mock(IntegrationEventPublisher.class);
        Instant now = Instant.parse("2026-11-29T00:00:00Z");
        OutboxEvent event =
                new OutboxEvent(
                        UUID.randomUUID(),
                        "TRANSFER",
                        UUID.randomUUID().toString(),
                        "TransferCompleted",
                        "{}",
                        "topic",
                        "key",
                        OutboxStatus.PROCESSING,
                        1,
                        now);
        when(repository.claimBatch(any(), eq(50), eq(8))).thenReturn(List.of(event));
        org.mockito.Mockito.doThrow(new IllegalStateException("Kafka unavailable"))
                .when(eventPublisher)
                .publish(event);
        OutboxProperties properties =
                new OutboxProperties(
                        true,
                        50,
                        Duration.ofSeconds(1),
                        8,
                        Duration.ofMinutes(2),
                        Duration.ofSeconds(2),
                        Duration.ofMinutes(5));
        OutboxPublisher publisher =
                new OutboxPublisher(
                        repository,
                        eventPublisher,
                        properties,
                        Clock.fixed(now, ZoneOffset.UTC),
                        new SimpleMeterRegistry());

        assertThat(publisher.publishBatch()).isEqualTo(1);

        ArgumentCaptor<Instant> nextAttempt = ArgumentCaptor.forClass(Instant.class);
        verify(repository)
                .markFailed(
                        eq(event.id()),
                        any(),
                        eq(2),
                        nextAttempt.capture(),
                        eq("Kafka unavailable"));
        assertThat(nextAttempt.getValue()).isEqualTo(now.plusSeconds(4));
    }
}
