package com.nguyencongnhat.fincore.system.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nguyencongnhat.fincore.outbox.application.port.out.OutboxRepository;
import com.nguyencongnhat.fincore.payout.application.port.out.PayoutRepository;
import com.nguyencongnhat.fincore.webhook.application.port.out.WebhookRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

class BacklogMetricsTest {
    @Test
    void gaugesReadCachedSnapshotsInsteadOfQueryingRepositories() {
        OutboxRepository outbox = mock(OutboxRepository.class);
        PayoutRepository payouts = mock(PayoutRepository.class);
        WebhookRepository webhooks = mock(WebhookRepository.class);
        when(outbox.backlogSize()).thenReturn(3L);
        when(payouts.backlogSize()).thenReturn(5L);
        when(webhooks.backlogSize()).thenReturn(7L);
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        BacklogMetrics metrics = new BacklogMetrics(outbox, payouts, webhooks, registry);

        metrics.refresh();

        assertThat(registry.get("fincore.outbox.backlog").gauge().value()).isEqualTo(3);
        assertThat(registry.get("fincore.payout.backlog").gauge().value()).isEqualTo(5);
        assertThat(registry.get("fincore.webhook.backlog").gauge().value()).isEqualTo(7);
        registry.getMeters().forEach(meter -> meter.measure().forEach(ignored -> {}));
        verify(outbox, times(1)).backlogSize();
        verify(payouts, times(1)).backlogSize();
        verify(webhooks, times(1)).backlogSize();
    }
}
