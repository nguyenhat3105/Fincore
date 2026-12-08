package com.nguyencongnhat.fincore.shared.observability;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.servlet.ServletException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class CorrelationIdFilterTest {
    private final CorrelationIdFilter filter = new CorrelationIdFilter();

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @Test
    void preservesValidCorrelationIdAndCleansMdc() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(CorrelationIdFilter.HEADER, "client-request_123");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertThat(response.getHeader(CorrelationIdFilter.HEADER)).isEqualTo("client-request_123");
        assertThat(MDC.get(CorrelationIdFilter.MDC_KEY)).isNull();
    }

    @Test
    void replacesUnsafeOrOversizedValues() {
        assertThat(CorrelationIdFilter.valid("line\nbreak"))
                .matches("[0-9a-f-]{36}")
                .doesNotContain("line");
        assertThat(CorrelationIdFilter.valid("a".repeat(65))).matches("[0-9a-f-]{36}");
        assertThat(CorrelationIdFilter.valid(null)).matches("[0-9a-f-]{36}");
    }

    @Test
    void cleansMdcWhenDownstreamFails() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThatThrownBy(
                        () ->
                                filter.doFilter(
                                        request,
                                        response,
                                        (ignoredRequest, ignoredResponse) -> {
                                            assertThat(MDC.get(CorrelationIdFilter.MDC_KEY))
                                                    .isNotBlank();
                                            throw new ServletException("downstream failure");
                                        }))
                .isInstanceOf(ServletException.class);
        assertThat(MDC.get(CorrelationIdFilter.MDC_KEY)).isNull();
    }
}
