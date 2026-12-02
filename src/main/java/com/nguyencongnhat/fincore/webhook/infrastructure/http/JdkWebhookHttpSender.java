package com.nguyencongnhat.fincore.webhook.infrastructure.http;

import com.nguyencongnhat.fincore.webhook.application.WebhookProperties;
import com.nguyencongnhat.fincore.webhook.application.port.out.WebhookHttpSender;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
class JdkWebhookHttpSender implements WebhookHttpSender {
    private final HttpClient client;
    private final Duration timeout;

    JdkWebhookHttpSender(WebhookProperties properties) {
        client =
                HttpClient.newBuilder()
                        .connectTimeout(properties.connectTimeout())
                        .followRedirects(HttpClient.Redirect.NEVER)
                        .build();
        timeout = properties.requestTimeout();
    }

    @Override
    public SendResult send(String endpoint, String body, Map<String, String> headers) {
        long start = System.nanoTime();
        try {
            HttpRequest.Builder builder =
                    HttpRequest.newBuilder(URI.create(endpoint))
                            .timeout(timeout)
                            .POST(
                                    HttpRequest.BodyPublishers.ofString(
                                            body, StandardCharsets.UTF_8));
            headers.forEach(builder::header);
            int status =
                    client.send(builder.build(), HttpResponse.BodyHandlers.discarding())
                            .statusCode();
            long duration = elapsed(start);
            if (status >= 200 && status < 300) return new SendResult.Delivered(status, duration);
            if (status == 408 || status == 425 || status == 429 || status >= 500)
                return new SendResult.RetryableFailure(status, "HTTP " + status, duration);
            return new SendResult.PermanentFailure(status, "HTTP " + status, duration);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new SendResult.RetryableFailure(null, "interrupted", elapsed(start));
        } catch (Exception e) {
            return new SendResult.RetryableFailure(
                    null, e.getClass().getSimpleName(), elapsed(start));
        }
    }

    private static long elapsed(long start) {
        return (System.nanoTime() - start) / 1_000_000;
    }
}
