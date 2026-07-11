package com.msmeerp.erp.web;

import java.time.Instant;
import java.util.Map;

/**
 * The one JSON shape every error response on this API takes, whether it
 * came from GlobalExceptionHandler (controller/dispatcher layer) or
 * RestAuthenticationEntryPoint/RestAccessDeniedHandler (security filter
 * layer, which runs before the dispatcher and so can't go through
 * GlobalExceptionHandler). traceId is the MDC requestId (see
 * RequestIdFilter) - the one thing to hand a user/support ticket so the
 * matching server-side log lines can be found instantly, without needing
 * a timestamp+message guess.
 */
public record ErrorResponse(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path,
        String traceId,
        Map<String, String> fieldErrors) {

    public ErrorResponse {
        fieldErrors = fieldErrors == null ? Map.of() : Map.copyOf(fieldErrors);
    }

    public static ErrorResponse of(int status, String error, String message, String path, String traceId) {
        return new ErrorResponse(Instant.now(), status, error, message, path, traceId, Map.of());
    }

    public static ErrorResponse withFieldErrors(
            int status, String error, String message, String path, String traceId,
            Map<String, String> fieldErrors) {
        return new ErrorResponse(Instant.now(), status, error, message, path, traceId, fieldErrors);
    }
}
