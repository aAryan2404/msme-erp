package com.msmeerp.erp.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.msmeerp.erp.web.ErrorResponse;
import com.msmeerp.erp.web.RequestIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

/**
 * Shared by RestAuthenticationEntryPoint and RestAccessDeniedHandler -
 * both run in the Spring Security filter chain, ahead of the
 * DispatcherServlet, so neither can rely on GlobalExceptionHandler
 * (@RestControllerAdvice only sees exceptions raised during dispatch).
 * This writes the same ErrorResponse JSON shape by hand instead, using
 * the app's actual Jackson ObjectMapper bean so Instant/record
 * serialization matches what the rest of the API produces.
 */
final class SecurityErrorResponseWriter {

    private SecurityErrorResponseWriter() {
    }

    static void write(
            HttpServletResponse response,
            HttpServletRequest request,
            ObjectMapper objectMapper,
            HttpStatus status,
            String message)
            throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        ErrorResponse body =
                ErrorResponse.withFieldErrors(
                        status.value(),
                        status.getReasonPhrase(),
                        message,
                        request.getRequestURI(),
                        MDC.get(RequestIdFilter.MDC_KEY),
                        Map.of());
        response.getWriter().write(objectMapper.writeValueAsString(body));
    }
}
