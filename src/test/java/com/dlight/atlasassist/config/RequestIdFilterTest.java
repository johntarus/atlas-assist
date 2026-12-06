package com.dlight.atlasassist.config;

import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class RequestIdFilterTest {

    private static final String UUID_FORMAT =
            "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";

    private final RequestIdFilter filter = new RequestIdFilter();

    @Test
    void generatesIdWhenNoneIsSupplied() throws Exception {
        MockHttpServletResponse response = run(null, new AtomicReference<>());

        assertThat(response.getHeader(RequestIdFilter.HEADER)).matches(UUID_FORMAT);
    }

    @Test
    void reusesSafeSuppliedId() throws Exception {
        MockHttpServletResponse response = run("client-req-42", new AtomicReference<>());

        assertThat(response.getHeader(RequestIdFilter.HEADER)).isEqualTo("client-req-42");
    }

    @Test
    void replacesUnsafeSuppliedId() throws Exception {
        // A forged log line, and an over-long value.
        for (String unsafe : new String[]{"abc\nERROR fake entry", "a".repeat(65)}) {
            MockHttpServletResponse response = run(unsafe, new AtomicReference<>());

            assertThat(response.getHeader(RequestIdFilter.HEADER)).matches(UUID_FORMAT);
        }
    }

    @Test
    void idIsInLoggingContextDuringRequestAndRemovedAfter() throws Exception {
        AtomicReference<String> idSeenByChain = new AtomicReference<>();

        MockHttpServletResponse response = run(null, idSeenByChain);

        assertThat(idSeenByChain.get()).isEqualTo(response.getHeader(RequestIdFilter.HEADER));
        assertThat(MDC.get(RequestIdFilter.MDC_KEY)).isNull();
    }

    private MockHttpServletResponse run(String suppliedId, AtomicReference<String> idSeenByChain)
            throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/support-cases");
        if (suppliedId != null) {
            request.addHeader(RequestIdFilter.HEADER, suppliedId);
        }
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response,
                (req, res) -> idSeenByChain.set(MDC.get(RequestIdFilter.MDC_KEY)));

        return response;
    }
}
