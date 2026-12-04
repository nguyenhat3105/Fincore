package com.nguyencongnhat.fincore.shared.ratelimit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nguyencongnhat.fincore.shared.api.ApiErrorResponse;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

public final class RateLimitFilter extends OncePerRequestFilter {
    private static final Logger LOGGER = LoggerFactory.getLogger(RateLimitFilter.class);

    private final RateLimitProperties properties;
    private final RateLimiter rateLimiter;
    private final ClientIdentityResolver identities;
    private final ObjectMapper objectMapper;
    private final MeterRegistry meters;
    private final Clock clock;

    public RateLimitFilter(
            RateLimitProperties properties,
            RateLimiter rateLimiter,
            ClientIdentityResolver identities,
            ObjectMapper objectMapper,
            MeterRegistry meters,
            Clock clock) {
        this.properties = properties;
        this.rateLimiter = rateLimiter;
        this.identities = identities;
        this.objectMapper = objectMapper;
        this.meters = meters;
        this.clock = clock;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (!properties.enabled()) {
            chain.doFilter(request, response);
            return;
        }
        var resolved = RateLimitPolicy.resolve(request);
        if (resolved.isEmpty()) {
            chain.doFilter(request, response);
            return;
        }
        RateLimitPolicy policy = resolved.get();
        try {
            RateLimitDecision decision = rateLimiter.consume(policy, identities.resolve(request));
            writeHeaders(response, decision);
            if (!decision.allowed()) {
                count(policy, "rejected");
                error(
                        response,
                        HttpStatus.TOO_MANY_REQUESTS.value(),
                        "RATE_LIMIT_EXCEEDED",
                        "Too many requests. Try again later.");
                return;
            }
            count(policy, "allowed");
            chain.doFilter(request, response);
        } catch (RuntimeException exception) {
            count(policy, policy.failClosed() ? "fail_closed" : "fail_open");
            LOGGER.warn("Rate limiter unavailable for policy={}", policy.metricTag());
            if (policy.failClosed()) {
                response.setHeader("Retry-After", "1");
                error(
                        response,
                        HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                        "RATE_LIMIT_UNAVAILABLE",
                        "Request protection is temporarily unavailable.");
                return;
            }
            chain.doFilter(request, response);
        }
    }

    private void writeHeaders(HttpServletResponse response, RateLimitDecision decision) {
        response.setHeader("X-RateLimit-Limit", Long.toString(decision.limit()));
        response.setHeader("X-RateLimit-Remaining", Long.toString(decision.remaining()));
        response.setHeader("X-RateLimit-Reset", Long.toString(decision.retryAfterSeconds()));
        if (!decision.allowed()) {
            response.setHeader("Retry-After", Long.toString(decision.retryAfterSeconds()));
        }
    }

    private void count(RateLimitPolicy policy, String outcome) {
        meters.counter(
                        "fincore.ratelimit.requests",
                        "policy",
                        policy.metricTag(),
                        "outcome",
                        outcome)
                .increment();
    }

    private void error(HttpServletResponse response, int status, String code, String message)
            throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(
                response.getOutputStream(),
                new ApiErrorResponse(code, message, Instant.now(clock)));
    }
}
