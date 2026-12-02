package com.nguyencongnhat.fincore.webhook.application;

import com.nguyencongnhat.fincore.webhook.application.port.in.WebhookUseCase;
import com.nguyencongnhat.fincore.webhook.application.port.out.WebhookRepository;
import com.nguyencongnhat.fincore.webhook.application.port.out.WebhookSecretStore;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WebhookService implements WebhookUseCase {
    public static final Set<String> SUPPORTED_EVENTS =
            Set.of(
                    "TransferCompleted",
                    "SettlementBatchReady",
                    "PayoutSucceeded",
                    "PayoutFailed",
                    "ReconciliationCompleted",
                    "ReconciliationDiscrepancyResolved");
    private final WebhookRepository repository;
    private final WebhookSecretStore secrets;
    private final WebhookProperties properties;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public WebhookService(
            WebhookRepository repository,
            WebhookSecretStore secrets,
            WebhookProperties properties,
            Clock clock) {
        this.repository = repository;
        this.secrets = secrets;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    @Transactional
    public CreatedWebhookSubscription create(
            UUID ownerId, String name, String endpoint, Set<String> eventTypes) {
        if (name == null
                || name.isBlank()
                || eventTypes == null
                || eventTypes.isEmpty()
                || !SUPPORTED_EVENTS.containsAll(eventTypes))
            throw new IllegalArgumentException("invalid webhook subscription");
        WebhookSecurity.validateEndpoint(endpoint, properties.allowPrivateAddresses());
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String secret = "whsec_" + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        var encrypted = secrets.encrypt(secret);
        Instant now = Instant.now(clock);
        var view =
                repository.createSubscription(
                        ownerId,
                        name,
                        endpoint,
                        secrets.hash(secret),
                        encrypted.encrypted(),
                        encrypted.iv(),
                        Set.copyOf(eventTypes),
                        now);
        return new CreatedWebhookSubscription(view, secret);
    }

    @Override
    public List<WebhookSubscriptionView> subscriptions(int limit) {
        validateLimit(limit);
        return repository.subscriptions(limit);
    }

    @Override
    @Transactional
    public WebhookSubscriptionView pause(UUID id) {
        return repository.changeStatus(id, "PAUSED", Instant.now(clock));
    }

    @Override
    @Transactional
    public WebhookSubscriptionView resume(UUID id) {
        return repository.changeStatus(id, "ACTIVE", Instant.now(clock));
    }

    @Override
    public List<WebhookDeliveryView> deliveries(String status, int limit) {
        validateLimit(limit);
        return repository.deliveries(status, limit);
    }

    private static void validateLimit(int limit) {
        if (limit < 1 || limit > 100) throw new IllegalArgumentException("invalid list limit");
    }
}
