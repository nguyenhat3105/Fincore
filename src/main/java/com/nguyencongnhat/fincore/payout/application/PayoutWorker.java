package com.nguyencongnhat.fincore.payout.application;

import com.nguyencongnhat.fincore.payout.application.port.out.PayoutProvider;
import com.nguyencongnhat.fincore.payout.application.port.out.PayoutProvider.PayoutRequest;
import com.nguyencongnhat.fincore.payout.application.port.out.PayoutProvider.PayoutResult;
import com.nguyencongnhat.fincore.payout.application.port.out.PayoutRepository;
import com.nguyencongnhat.fincore.payout.domain.PayoutInstruction;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class PayoutWorker {
    private final PayoutRepository repository;
    private final PayoutProvider provider;
    private final PayoutResultHandler resultHandler;
    private final PayoutProperties properties;
    private final Clock clock;
    private final Timer providerTimer;
    private final String workerId = UUID.randomUUID().toString();

    public PayoutWorker(
            PayoutRepository repository,
            PayoutProvider provider,
            PayoutResultHandler resultHandler,
            PayoutProperties properties,
            Clock clock,
            MeterRegistry registry) {
        this.repository = repository;
        this.provider = provider;
        this.resultHandler = resultHandler;
        this.properties = properties;
        this.clock = clock;
        this.providerTimer = registry.timer("fincore.payout.provider.duration");
        registry.gauge("fincore.payout.backlog", repository, PayoutRepository::backlogSize);
    }

    public int processBatch() {
        List<PayoutInstruction> claimed =
                repository.claimBatch(workerId, properties.batchSize(), properties.maxAttempts());
        for (PayoutInstruction payout : claimed) {
            PayoutResult result;
            try {
                result =
                        providerTimer.record(
                                () ->
                                        provider.execute(
                                                new PayoutRequest(
                                                        payout.id(),
                                                        payout.settlementBatchId(),
                                                        payout.amountMinor(),
                                                        payout.currency().getCurrencyCode(),
                                                        payout.idempotencyKey())));
            } catch (RuntimeException exception) {
                result =
                        new PayoutResult.RetryableFailure(
                                "PROVIDER_EXCEPTION", safeMessage(exception));
            }
            resultHandler.handle(payout, result);
        }
        return claimed.size();
    }

    public int recoverStale() {
        Instant now = Instant.now(clock);
        return repository.recoverStale(
                now.minus(properties.processingTimeout()), now.plus(properties.initialBackoff()));
    }

    private static String safeMessage(RuntimeException exception) {
        String message =
                exception.getMessage() == null
                        ? exception.getClass().getSimpleName()
                        : exception.getMessage();
        return message.substring(0, Math.min(500, message.length()));
    }
}
