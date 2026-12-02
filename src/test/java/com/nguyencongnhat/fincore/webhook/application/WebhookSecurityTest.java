package com.nguyencongnhat.fincore.webhook.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class WebhookSecurityTest {
    @Test
    void signsRawBodyDeterministicallyAndRejectsUnsafeProductionEndpoints() {
        String first = WebhookSecurity.sign("secret", 1_700_000_000L, "{\"event\":1}");
        String second = WebhookSecurity.sign("secret", 1_700_000_000L, "{\"event\":1}");
        assertThat(first).isEqualTo(second).startsWith("v1=");
        assertThat(WebhookSecurity.sign("secret", 1_700_000_001L, "{\"event\":1}"))
                .isNotEqualTo(first);
        assertThatThrownBy(() -> WebhookSecurity.validateEndpoint("https://127.0.0.1/hook", false))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(
                        () ->
                                WebhookSecurity.validateEndpoint(
                                        "https://user:pass@example.com/hook", false))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> WebhookSecurity.validateEndpoint("http://example.com/hook", false))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
