package com.nguyencongnhat.fincore.shared.ratelimit;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

@Configuration
@EnableConfigurationProperties(RateLimitProperties.class)
public class RateLimitConfiguration {
    @Bean
    RateLimiter rateLimiter(StringRedisTemplate redis, RateLimitProperties properties) {
        return new RedisRateLimiter(redis, properties);
    }

    @Bean
    ClientIdentityResolver clientIdentityResolver(RateLimitProperties properties) {
        return new ClientIdentityResolver(properties.trustForwardedFor());
    }

    @Bean
    RateLimitFilter rateLimitFilter(
            RateLimitProperties properties,
            RateLimiter limiter,
            ClientIdentityResolver identities,
            ObjectMapper objectMapper,
            MeterRegistry meters,
            Clock clock) {
        return new RateLimitFilter(properties, limiter, identities, objectMapper, meters, clock);
    }

    @Bean
    FilterRegistrationBean<RateLimitFilter> disableContainerRegistration(
            RateLimitFilter rateLimitFilter) {
        FilterRegistrationBean<RateLimitFilter> registration =
                new FilterRegistrationBean<>(rateLimitFilter);
        registration.setEnabled(false);
        return registration;
    }
}
