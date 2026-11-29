package com.nguyencongnhat.fincore.payout.infrastructure.scheduling;

import com.nguyencongnhat.fincore.payout.application.PayoutWorker;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "fincore.payout", name = "enabled", havingValue = "true")
class PayoutPollingJob {
    private final PayoutWorker worker;
    private final AtomicBoolean running = new AtomicBoolean();

    PayoutPollingJob(PayoutWorker worker) {
        this.worker = worker;
    }

    @Scheduled(fixedDelayString = "${fincore.payout.poll-interval:PT2S}")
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
