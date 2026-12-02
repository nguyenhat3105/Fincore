package com.nguyencongnhat.fincore.webhook.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.Set;

public record CreateWebhookSubscriptionRequest(
        @NotBlank String name, @NotBlank String endpointUrl, @NotEmpty Set<String> eventTypes) {}
