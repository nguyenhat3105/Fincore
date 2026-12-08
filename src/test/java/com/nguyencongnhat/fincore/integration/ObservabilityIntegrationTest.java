package com.nguyencongnhat.fincore.integration;

import static org.assertj.core.api.Assertions.assertThat;

import io.micrometer.core.instrument.MeterRegistry;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
class ObservabilityIntegrationTest extends AbstractIntegrationTest {
    @Autowired private TestRestTemplate rest;
    @Autowired private MeterRegistry meters;

    @Test
    void correlationIdIsReturnedAndPrometheusRequiresAuthentication() {
        HttpHeaders correlationHeaders = new HttpHeaders();
        correlationHeaders.set("X-Correlation-ID", "integration-observability-1");
        ResponseEntity<Map> info =
                rest.exchange(
                        "/api/v1/system/info",
                        HttpMethod.GET,
                        new HttpEntity<>(correlationHeaders),
                        Map.class);

        assertThat(info.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(info.getHeaders().getFirst("X-Correlation-ID"))
                .isEqualTo("integration-observability-1");
        assertThat(rest.getForEntity("/actuator/prometheus", String.class).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void authenticatedUserCanScrapePrometheusMetrics() {
        String email = "metrics-" + UUID.randomUUID() + "@example.com";
        rest.postForEntity(
                "/api/v1/auth/register",
                Map.of("email", email, "password", "Secure123"),
                Map.class);
        ResponseEntity<Map> login =
                rest.postForEntity(
                        "/api/v1/auth/login",
                        Map.of("email", email, "password", "Secure123"),
                        Map.class);
        String token = login.getBody().get("accessToken").toString();
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);

        ResponseEntity<String> scrape =
                rest.exchange(
                        "/actuator/prometheus",
                        HttpMethod.GET,
                        new HttpEntity<>(headers),
                        String.class);

        assertThat(scrape.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(scrape.getBody()).contains("http_server_requests");
        assertThat(meters.find("fincore.outbox.backlog").gauge()).isNotNull();
    }
}
