package com.nguyencongnhat.fincore.webhook.application;

public class WebhookNotFoundException extends RuntimeException {
    public WebhookNotFoundException() {
        super("webhook resource was not found");
    }
}
