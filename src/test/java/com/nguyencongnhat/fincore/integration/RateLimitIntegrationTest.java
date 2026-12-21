package com.nguyencongnhat.fincore.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.nguyencongnhat.fincore.shared.ratelimit.RateLimitDecision;
import com.nguyencongnhat.fincore.shared.ratelimit.RateLimitPolicy;
import com.nguyencongnhat.fincore.shared.ratelimit.RateLimiter;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
@TestPropertySource(
        properties = {
            "fincore.rate-limit.enabled=true",
            "fincore.rate-limit.key-prefix=fincore:test:ratelimit",
            "fincore.rate-limit.login.requests=2",
            "fincore.rate-limit.login.window=PT10M",
            "fincore.rate-limit.transfer.requests=7",
            "fincore.rate-limit.transfer.window=PT1M"
        })
class RateLimitIntegrationTest extends AbstractIntegrationTest {
    @Autowired private RateLimiter rateLimiter;
    @Autowired private TestRestTemplate rest;

    @Test
    void redisScriptEnforcesOneAtomicQuotaAcrossConcurrentCallers() throws Exception {
        String subject = "user:" + UUID.randomUUID();
        List<Callable<RateLimitDecision>> calls =
                java.util.stream.IntStream.range(0, 20)
                        .mapToObj(
                                ignored ->
                                        (Callable<RateLimitDecision>)
                                                () ->
                                                        rateLimiter.consume(
                                                                RateLimitPolicy.TRANSFER, subject))
                        .toList();

        List<RateLimitDecision> decisions;
        try (var executor = Executors.newFixedThreadPool(8)) {
            decisions =
                    executor.invokeAll(calls).stream()
                            .map(
                                    future -> {
                                        try {
                                            return future.get();
                                        } catch (Exception exception) {
                                            throw new AssertionError(exception);
                                        }
                                    })
                            .toList();
        }

        assertThat(decisions).filteredOn(RateLimitDecision::allowed).hasSize(7);
        assertThat(decisions).filteredOn(decision -> !decision.allowed()).hasSize(13);
        assertThat(decisions).allMatch(decision -> decision.retryAfterSeconds() > 0);
    }

    @Test
    void loginReturnsStandardHeadersAndTooManyRequests() {
        rest.getRestTemplate().setRequestFactory(new SimpleClientHttpRequestFactory());
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(org.springframework.http.MediaType.APPLICATION_JSON);
        HttpEntity<String> request =
                new HttpEntity<>(
                        "{\"email\":\"missing@example.com\",\"password\":\"not-a-password\"}",
                        headers);

        var first = rest.exchange("/api/v1/auth/login", HttpMethod.POST, request, String.class);
        var second = rest.exchange("/api/v1/auth/login", HttpMethod.POST, request, String.class);
        var rejected = rest.exchange("/api/v1/auth/login", HttpMethod.POST, request, String.class);

        assertThat(first.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(second.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(first.getHeaders().getFirst("X-RateLimit-Limit")).isEqualTo("2");
        assertThat(rejected.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(rejected.getHeaders().getFirst("Retry-After")).isNotBlank();
        assertThat(rejected.getBody()).contains("RATE_LIMIT_EXCEEDED");
    }
}
