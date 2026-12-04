package com.nguyencongnhat.fincore.shared.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class ClientIdentityResolverTest {
    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void authenticatedIdentityDoesNotExposeTheSubject() {
        SecurityContextHolder.getContext()
                .setAuthentication(
                        UsernamePasswordAuthenticationToken.authenticated(
                                "customer-123", null, List.of()));

        String identity = new ClientIdentityResolver(false).resolve(new MockHttpServletRequest());

        assertThat(identity).startsWith("user:").doesNotContain("customer-123");
    }

    @Test
    void forwardedAddressIsTrustedOnlyWhenExplicitlyEnabled() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.1");
        request.addHeader("X-Forwarded-For", "203.0.113.9, 10.0.0.2");

        assertThat(new ClientIdentityResolver(false).resolve(request))
                .isNotEqualTo(new ClientIdentityResolver(true).resolve(request));
    }
}
