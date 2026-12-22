package com.ablsoft.inventory.web;

import com.ablsoft.inventory.web.interceptor.CorrelationIdFilter;
import com.ablsoft.inventory.web.interceptor.RequestCorrelation;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class CorrelationIdFilterTest {

    private final CorrelationIdFilter filter = new CorrelationIdFilter();

    private String run(String incoming, AtomicReference<String> mdcDuringRequest) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/products");
        if (incoming != null) {
            request.addHeader(RequestCorrelation.HEADER, incoming);
        }
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain() {
            @Override
            public void doFilter(jakarta.servlet.ServletRequest req, jakarta.servlet.ServletResponse res) {
                mdcDuringRequest.set(MDC.get(RequestCorrelation.MDC_KEY));
            }
        });
        assertThat(request.getAttribute(RequestCorrelation.ATTRIBUTE)).isEqualTo(response.getHeader(RequestCorrelation.HEADER));
        return response.getHeader(RequestCorrelation.HEADER);
    }

    @Test
    void propagatesSafeClientRequestId() throws Exception {
        AtomicReference<String> mdc = new AtomicReference<>();

        assertThat(run("abc-123_X.y", mdc)).isEqualTo("abc-123_X.y");
        assertThat(mdc.get()).isEqualTo("abc-123_X.y");
        assertThat(MDC.get(RequestCorrelation.MDC_KEY)).isNull();
    }

    @Test
    void generatesIdWhenMissing() throws Exception {
        assertThat(run(null, new AtomicReference<>())).matches("[0-9a-f-]{36}");
    }

    @Test
    void replacesUnsafeIds() throws Exception {
        assertThat(run("bad id\r\ninjected", new AtomicReference<>())).matches("[0-9a-f-]{36}");
        assertThat(run("x".repeat(65), new AtomicReference<>())).matches("[0-9a-f-]{36}");
    }
}
