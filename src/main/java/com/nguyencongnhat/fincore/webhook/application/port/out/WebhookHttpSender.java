package com.nguyencongnhat.fincore.webhook.application.port.out;

import java.util.Map;

public interface WebhookHttpSender {
    SendResult send(String endpointUrl, String body, Map<String, String> headers);

    sealed interface SendResult {
        record Delivered(int status, long durationMs) implements SendResult {}

        record RetryableFailure(Integer status, String message, long durationMs)
                implements SendResult {}

        record PermanentFailure(Integer status, String message, long durationMs)
                implements SendResult {}
    }
}
