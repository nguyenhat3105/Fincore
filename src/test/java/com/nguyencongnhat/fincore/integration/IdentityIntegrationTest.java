package com.nguyencongnhat.fincore.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
class IdentityIntegrationTest extends AbstractIntegrationTest {
    @Autowired private TestRestTemplate rest;
    @Autowired private JdbcTemplate jdbc;

    @Test
    void registerLoginAndCurrentUserFlowIsSecured() {
        Map<String, String> registration =
                Map.of("email", "Customer@Example.COM", "password", "Secure123");

        ResponseEntity<Map> registered =
                rest.postForEntity("/api/v1/auth/register", registration, Map.class);

        assertThat(registered.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(registered.getBody()).containsEntry("email", "customer@example.com");
        assertThat(registered.getBody().get("roles").toString()).contains("CUSTOMER");
        Map<String, Object> stored =
                jdbc.queryForMap(
                        "select email, password_hash from fincore.users where email = ?",
                        "customer@example.com");
        assertThat(stored.get("email")).isEqualTo("customer@example.com");
        assertThat(stored.get("password_hash").toString())
                .startsWith("$2")
                .doesNotContain("Secure123");
        assertThat(
                        jdbc.queryForObject(
                                "select count(*) from fincore.audit_logs where action = 'USER_REGISTERED'",
                                Integer.class))
                .isEqualTo(1);

        ResponseEntity<Map> duplicate =
                rest.postForEntity("/api/v1/auth/register", registration, Map.class);
        assertThat(duplicate.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(duplicate.getBody()).containsEntry("code", "EMAIL_ALREADY_EXISTS");

        ResponseEntity<Map> invalidLogin =
                rest.postForEntity(
                        "/api/v1/auth/login",
                        Map.of("email", "customer@example.com", "password", "Incorrect123"),
                        Map.class);
        assertThat(invalidLogin.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(invalidLogin.getBody()).containsEntry("code", "INVALID_CREDENTIALS");

        ResponseEntity<Map> login =
                rest.postForEntity(
                        "/api/v1/auth/login",
                        Map.of("email", "customer@example.com", "password", "Secure123"),
                        Map.class);
        assertThat(login.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(login.getBody()).containsEntry("tokenType", "Bearer");
        assertThat(login.getBody()).containsEntry("expiresIn", 900);
        String token = login.getBody().get("accessToken").toString();
        assertThat(token).isNotBlank();
        assertThat(
                        jdbc.queryForObject(
                                "select count(*) from fincore.audit_logs where action = 'USER_LOGIN_SUCCEEDED'",
                                Integer.class))
                .isEqualTo(1);

        ResponseEntity<Map> anonymous = rest.getForEntity("/api/v1/users/me", Map.class);
        assertThat(anonymous.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        headers.setAccept(java.util.List.of(MediaType.APPLICATION_JSON));
        ResponseEntity<Map> currentUser =
                rest.exchange(
                        "/api/v1/users/me", HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat(currentUser.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(currentUser.getBody())
                .containsEntry("email", "customer@example.com")
                .containsEntry("status", "ACTIVE");
        assertThat(currentUser.getBody().get("roles").toString()).contains("CUSTOMER");

        ResponseEntity<Map> adminOnly =
                rest.exchange(
                        "/api/v1/admin/users",
                        HttpMethod.GET,
                        new HttpEntity<>(headers),
                        Map.class);
        assertThat(adminOnly.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }
}
