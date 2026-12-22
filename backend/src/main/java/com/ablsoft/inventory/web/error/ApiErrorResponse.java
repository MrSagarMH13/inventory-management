package com.ablsoft.inventory.web.error;

import com.ablsoft.inventory.exception.ErrorDetail;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.List;

/**
 * The one and only error body returned by the API. Every failure – validation, business
 * rule, infrastructure – is rendered in this shape so clients need a single parser.
 */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record ApiErrorResponse(
        Instant timestamp,
        int status,
        String error,
        String code,
        String message,
        String path,
        String requestId,
        List<ErrorDetail> details,
        Integer totalErrors) {
}
