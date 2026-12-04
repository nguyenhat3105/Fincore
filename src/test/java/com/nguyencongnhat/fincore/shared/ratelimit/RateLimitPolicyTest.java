package com.nguyencongnhat.fincore.shared.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class RateLimitPolicyTest {
    @Test
    void resolvesProtectedWriteAndReadRoutes() {
        assertThat(resolve("POST", "/api/v1/auth/login")).contains(RateLimitPolicy.LOGIN);
        assertThat(resolve("POST", "/api/v1/transfers")).contains(RateLimitPolicy.TRANSFER);
        assertThat(resolve("GET", "/api/v1/transfers"))
                .contains(RateLimitPolicy.AUTHENTICATED_READ);
        assertThat(resolve("POST", "/api/v1/admin/webhook-subscriptions"))
                .contains(RateLimitPolicy.ADMIN);
    }

    @Test
    void ignoresHealthAndUnknownRoutes() {
        assertThat(resolve("GET", "/actuator/health")).isEmpty();
        assertThat(resolve("GET", "/unmapped")).isEmpty();
    }

    private static java.util.Optional<RateLimitPolicy> resolve(String method, String path) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.setRequestURI(path);
        return RateLimitPolicy.resolve(request);
    }
}
