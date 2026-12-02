package com.nguyencongnhat.fincore.webhook.api;

import com.nguyencongnhat.fincore.webhook.application.*;
import com.nguyencongnhat.fincore.webhook.application.port.in.WebhookUseCase;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin")
public class WebhookController {
    private final WebhookUseCase webhooks;

    public WebhookController(WebhookUseCase webhooks) {
        this.webhooks = webhooks;
    }

    @PostMapping("/webhook-subscriptions")
    @ResponseStatus(HttpStatus.CREATED)
    CreatedWebhookSubscriptionResponse create(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateWebhookSubscriptionRequest request) {
        CreatedWebhookSubscription created =
                webhooks.create(
                        UUID.fromString(jwt.getSubject()),
                        request.name(),
                        request.endpointUrl(),
                        request.eventTypes());
        return new CreatedWebhookSubscriptionResponse(created.subscription(), created.secret());
    }

    @GetMapping("/webhook-subscriptions")
    List<WebhookSubscriptionView> subscriptions(@RequestParam(defaultValue = "20") int limit) {
        return webhooks.subscriptions(limit);
    }

    @PostMapping("/webhook-subscriptions/{id}/pause")
    WebhookSubscriptionView pause(@PathVariable UUID id) {
        return webhooks.pause(id);
    }

    @PostMapping("/webhook-subscriptions/{id}/resume")
    WebhookSubscriptionView resume(@PathVariable UUID id) {
        return webhooks.resume(id);
    }

    @GetMapping("/webhook-deliveries")
    List<WebhookDeliveryView> deliveries(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "20") int limit) {
        return webhooks.deliveries(status, limit);
    }
}
