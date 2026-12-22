package com.ablsoft.inventory.web.interceptor;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.MDC;

/** Constants and helpers shared by everything that deals with the request correlation id. */
public final class RequestCorrelation {

    public static final String HEADER = "X-Request-Id";
    public static final String MDC_KEY = "requestId";
    public static final String ATTRIBUTE = RequestCorrelation.class.getName() + ".requestId";

    private RequestCorrelation() {
    }

    public static String currentRequestId(HttpServletRequest request) {
        Object attribute = request.getAttribute(ATTRIBUTE);
        return attribute != null ? attribute.toString() : MDC.get(MDC_KEY);
    }
}
