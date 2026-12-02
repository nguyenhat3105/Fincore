package com.nguyencongnhat.fincore.webhook.infrastructure.scheduling;

import com.nguyencongnhat.fincore.webhook.application.WebhookWorker;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "fincore.webhook", name = "enabled", havingValue = "true")
class WebhookPollingJob {
    private final WebhookWorker worker;
    private final AtomicBoolean running = new AtomicBoolean();

    WebhookPollingJob(WebhookWorker worker) {
        this.worker = worker;
    }

    @Scheduled(fixedDelayString = "${fincore.webhook.poll-interval:PT2S}")
    void poll() {
        if (!running.compareAndSet(false, true)) return;
        try {
            worker.recoverStale();
            worker.processBatch();
        } finally {
            running.set(false);
        }
    }
}
