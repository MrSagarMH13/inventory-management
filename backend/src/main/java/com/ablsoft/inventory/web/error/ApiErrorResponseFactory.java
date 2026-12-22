package com.ablsoft.inventory.web.error;

import com.ablsoft.inventory.exception.ErrorCode;
import com.ablsoft.inventory.exception.ErrorDetail;
import com.ablsoft.inventory.web.interceptor.RequestCorrelation;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

/** Builds {@link ApiErrorResponse}s so the format is defined in exactly one place. */
@Component
public class ApiErrorResponseFactory {

    /** Upper bound of details returned to the client; the total is always reported. */
    static final int MAX_DETAILS = 200;

    private final Clock clock;

    public ApiErrorResponseFactory(Clock clock) {
        this.clock = clock;
    }

    public ResponseEntity<ApiErrorResponse> build(ErrorCode code, String message, List<ErrorDetail> details,
                                                  HttpServletRequest request) {
        List<ErrorDetail> safeDetails = details == null ? List.of() : details;
        List<ErrorDetail> truncated = safeDetails.size() > MAX_DETAILS ? safeDetails.subList(0, MAX_DETAILS) : safeDetails;
        ApiErrorResponse body = new ApiErrorResponse(
                Instant.now(clock),
                code.status().value(),
                code.status().getReasonPhrase(),
                code.name(),
                message == null || message.isBlank() ? code.defaultMessage() : message,
                request.getRequestURI(),
                RequestCorrelation.currentRequestId(request),
                List.copyOf(truncated),
                safeDetails.isEmpty() ? null : safeDetails.size());
        return ResponseEntity.status(code.status()).body(body);
    }

    public ResponseEntity<ApiErrorResponse> build(ErrorCode code, HttpServletRequest request) {
        return build(code, null, List.of(), request);
    }
}
