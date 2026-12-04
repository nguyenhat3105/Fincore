package com.nguyencongnhat.fincore.shared.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RateLimitFilterTest {
    @Test
    void anonymousProtectionFailsClosedWhenRedisIsUnavailable() throws Exception {
        RateLimitFilter filter = filter((policy, subject) -> fail());
        MockHttpServletRequest request = request("POST", "/api/v1/auth/login");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(503);
        assertThat(response.getContentAsString()).contains("RATE_LIMIT_UNAVAILABLE");
        assertThat(chain.getRequest()).isNull();
    }

    @Test
    void authenticatedBusinessApiFailsOpenWhenRedisIsUnavailable() throws Exception {
        RateLimitFilter filter = filter((policy, subject) -> fail());
        MockHttpServletRequest request = request("POST", "/api/v1/transfers");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertThat(chain.getRequest()).isSameAs(request);
        assertThat(response.getStatus()).isEqualTo(200);
    }

    @Test
    void rejectedRequestIncludesQuotaAndRetryHeaders() throws Exception {
        RateLimitFilter filter = filter((policy, subject) -> RateLimitDecision.rejected(20, 42));
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request("POST", "/api/v1/transfers"), response, new MockFilterChain());

        assertThat(response.getStatus()).isEqualTo(429);
        assertThat(response.getHeader("X-RateLimit-Limit")).isEqualTo("20");
        assertThat(response.getHeader("X-RateLimit-Remaining")).isEqualTo("0");
        assertThat(response.getHeader("Retry-After")).isEqualTo("42");
    }

    private static RateLimitFilter filter(RateLimiter limiter) {
        RateLimitProperties properties =
                new RateLimitProperties(
                        true,
                        "fincore:test",
                        false,
                        limit(5),
                        limit(5),
                        limit(20),
                        limit(10),
                        limit(30),
                        limit(120));
        return new RateLimitFilter(
                properties,
                limiter,
                new ClientIdentityResolver(false),
                new ObjectMapper().findAndRegisterModules(),
                new SimpleMeterRegistry(),
                Clock.systemUTC());
    }

    private static RateLimitPolicy.Limit limit(long requests) {
        return new RateLimitPolicy.Limit(requests, Duration.ofMinutes(1));
    }

    private static MockHttpServletRequest request(String method, String path) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.setRequestURI(path);
        return request;
    }

    private static RateLimitDecision fail() {
        throw new IllegalStateException("Redis unavailable");
    }
}
