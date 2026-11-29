package com.nguyencongnhat.fincore.payout.application;

import com.nguyencongnhat.fincore.payout.application.port.out.PayoutOutboxRecorder;
import com.nguyencongnhat.fincore.payout.application.port.out.PayoutProvider.PayoutResult;
import com.nguyencongnhat.fincore.payout.application.port.out.PayoutRepository;
import com.nguyencongnhat.fincore.payout.domain.PayoutInstruction;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PayoutResultHandler {
    private final PayoutRepository repository;
    private final PayoutOutboxRecorder outbox;
    private final PayoutProperties properties;
    private final Clock clock;
    private final Counter succeeded;
    private final Counter failed;
    private final Counter retried;

    public PayoutResultHandler(
            PayoutRepository repository,
            PayoutOutboxRecorder outbox,
            PayoutProperties properties,
            Clock clock,
            MeterRegistry registry) {
        this.repository = repository;
        this.outbox = outbox;
        this.properties = properties;
        this.clock = clock;
        this.succeeded = registry.counter("fincore.payout.succeeded");
        this.failed = registry.counter("fincore.payout.failed");
        this.retried = registry.counter("fincore.payout.retried");
    }

    @Transactional
    public void handle(PayoutInstruction payout, PayoutResult result) {
        Instant now = Instant.now(clock);
        if (result instanceof PayoutResult.Succeeded success) {
            repository.markSucceeded(payout, success.providerReference(), now);
            outbox.recordSucceeded(payout, success.providerReference(), now);
            succeeded.increment();
        } else if (result instanceof PayoutResult.RetryableFailure retryable
                && payout.attemptCount() < properties.maxAttempts()) {
            repository.markRetry(
                    payout,
                    now.plus(backoff(payout.attemptCount())),
                    retryable.code(),
                    retryable.message(),
                    now);
            retried.increment();
        } else {
            String code;
            String message;
            if (result instanceof PayoutResult.PermanentFailure permanent) {
                code = permanent.code();
                message = permanent.message();
            } else if (result instanceof PayoutResult.RetryableFailure retryable) {
                code = "MAX_ATTEMPTS_" + retryable.code();
                message = retryable.message();
            } else throw new IllegalStateException("unsupported payout result");
            repository.markFailed(payout, code, message, now);
            outbox.recordFailed(payout, code, now);
            failed.increment();
        }
    }

    private Duration backoff(int attempts) {
        long multiplier = 1L << Math.min(Math.max(attempts - 1, 0), 20);
        Duration calculated = properties.initialBackoff().multipliedBy(multiplier);
        return calculated.compareTo(properties.maxBackoff()) > 0
                ? properties.maxBackoff()
                : calculated;
    }
}
