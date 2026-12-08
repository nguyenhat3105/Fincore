package com.nguyencongnhat.fincore.system.infrastructure;

import com.nguyencongnhat.fincore.outbox.application.port.out.OutboxRepository;
import com.nguyencongnhat.fincore.payout.application.port.out.PayoutRepository;
import com.nguyencongnhat.fincore.webhook.application.port.out.WebhookRepository;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.concurrent.atomic.AtomicLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class BacklogMetrics {
    private static final Logger LOGGER = LoggerFactory.getLogger(BacklogMetrics.class);

    private final OutboxRepository outbox;
    private final PayoutRepository payouts;
    private final WebhookRepository webhooks;
    private final AtomicLong outboxBacklog = new AtomicLong();
    private final AtomicLong payoutBacklog = new AtomicLong();
    private final AtomicLong webhookBacklog = new AtomicLong();

    public BacklogMetrics(
            OutboxRepository outbox,
            PayoutRepository payouts,
            WebhookRepository webhooks,
            MeterRegistry registry) {
        this.outbox = outbox;
        this.payouts = payouts;
        this.webhooks = webhooks;
        registry.gauge("fincore.outbox.backlog", outboxBacklog);
        registry.gauge("fincore.payout.backlog", payoutBacklog);
        registry.gauge("fincore.webhook.backlog", webhookBacklog);
    }

    @Scheduled(
            fixedDelayString = "${fincore.observability.backlog-refresh-interval:PT10S}",
            initialDelayString = "${fincore.observability.backlog-refresh-initial-delay:PT5S}")
    public void refresh() {
        refresh("outbox", outboxBacklog, outbox::backlogSize);
        refresh("payout", payoutBacklog, payouts::backlogSize);
        refresh("webhook", webhookBacklog, webhooks::backlogSize);
    }

    private static void refresh(String component, AtomicLong target, BacklogSupplier supplier) {
        try {
            target.set(supplier.get());
        } catch (RuntimeException exception) {
            LOGGER.warn("Backlog metric refresh failed for component={}", component);
        }
    }

    @FunctionalInterface
    private interface BacklogSupplier {
        long get();
    }
}
