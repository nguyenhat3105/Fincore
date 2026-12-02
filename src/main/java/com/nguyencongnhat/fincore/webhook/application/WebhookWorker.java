package com.nguyencongnhat.fincore.webhook.application;

import com.nguyencongnhat.fincore.webhook.application.port.out.WebhookHttpSender;
import com.nguyencongnhat.fincore.webhook.application.port.out.WebhookHttpSender.SendResult;
import com.nguyencongnhat.fincore.webhook.application.port.out.WebhookRepository;
import com.nguyencongnhat.fincore.webhook.application.port.out.WebhookSecretStore;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class WebhookWorker {
    private final WebhookRepository repository;
    private final WebhookHttpSender sender;
    private final WebhookSecretStore secrets;
    private final WebhookProperties properties;
    private final Clock clock;
    private final String workerId = UUID.randomUUID().toString();
    private final Counter delivered;
    private final Counter failed;
    private final Counter retried;

    public WebhookWorker(
            WebhookRepository repository,
            WebhookHttpSender sender,
            WebhookSecretStore secrets,
            WebhookProperties properties,
            Clock clock,
            MeterRegistry registry) {
        this.repository = repository;
        this.sender = sender;
        this.secrets = secrets;
        this.properties = properties;
        this.clock = clock;
        delivered = registry.counter("fincore.webhook.deliveries.delivered");
        failed = registry.counter("fincore.webhook.deliveries.failed");
        retried = registry.counter("fincore.webhook.deliveries.retried");
        registry.gauge(
                "fincore.webhook.deliveries.pending", repository, WebhookRepository::backlogSize);
    }

    public int processBatch() {
        var batch =
                repository.claimBatch(workerId, properties.batchSize(), properties.maxAttempts());
        for (WebhookDelivery delivery : batch) {
            SendResult result;
            Instant now = Instant.now(clock);
            long timestamp = now.getEpochSecond();
            try {
                WebhookSecurity.validateEndpoint(
                        delivery.endpointUrl(), properties.allowPrivateAddresses());
                String secret = secrets.decrypt(delivery.encryptedSecret(), delivery.secretIv());
                Map<String, String> headers =
                        Map.of(
                                "Content-Type",
                                "application/json",
                                "User-Agent",
                                "FINCORE-Webhooks/1.0",
                                "X-Fincore-Event-Id",
                                delivery.eventId().toString(),
                                "X-Fincore-Event-Type",
                                delivery.eventType(),
                                "X-Fincore-Delivery-Id",
                                delivery.id().toString(),
                                "X-Fincore-Timestamp",
                                Long.toString(timestamp),
                                "X-Fincore-Signature",
                                WebhookSecurity.sign(secret, timestamp, delivery.payload()));
                result = sender.send(delivery.endpointUrl(), delivery.payload(), headers);
            } catch (RuntimeException e) {
                result = new SendResult.RetryableFailure(null, safe(e), 0);
            }
            handle(delivery, result, Instant.now(clock));
        }
        return batch.size();
    }

    public int recoverStale() {
        Instant now = Instant.now(clock);
        return repository.recoverStale(
                now.minus(properties.processingTimeout()), now.plus(properties.initialBackoff()));
    }

    private void handle(WebhookDelivery d, SendResult result, Instant now) {
        if (result instanceof SendResult.Delivered ok) {
            repository.markDelivered(d, ok.status(), ok.durationMs(), now);
            delivered.increment();
        } else if (result instanceof SendResult.RetryableFailure retry
                && d.attemptCount() < properties.maxAttempts()) {
            repository.markRetry(
                    d,
                    retry.status(),
                    retry.message(),
                    retry.durationMs(),
                    now.plus(backoff(d.attemptCount())),
                    now);
            retried.increment();
        } else {
            Integer status;
            String message;
            long duration;
            if (result instanceof SendResult.PermanentFailure permanent) {
                status = permanent.status();
                message = permanent.message();
                duration = permanent.durationMs();
            } else if (result instanceof SendResult.RetryableFailure retry) {
                status = retry.status();
                message = "max attempts: " + retry.message();
                duration = retry.durationMs();
            } else throw new IllegalStateException("unsupported webhook result");
            repository.markFailed(d, status, message, duration, now);
            failed.increment();
        }
    }

    private Duration backoff(int attempt) {
        long multiplier = 1L << Math.min(Math.max(attempt - 1, 0), 20);
        Duration calculated = properties.initialBackoff().multipliedBy(multiplier);
        return calculated.compareTo(properties.maxBackoff()) > 0
                ? properties.maxBackoff()
                : calculated;
    }

    private static String safe(RuntimeException e) {
        String m = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        return m.substring(0, Math.min(500, m.length()));
    }
}
