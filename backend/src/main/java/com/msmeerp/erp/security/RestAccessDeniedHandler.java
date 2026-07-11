package com.msmeerp.erp.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

/**
 * The authenticated-but-not-allowed counterpart to
 * RestAuthenticationEntryPoint - fires for a URL-pattern-level
 * authorization denial (e.g. a future .hasAuthority(...) rule in
 * SecurityConfig), which likewise happens in the filter chain before the
 * DispatcherServlet and so can't go through GlobalExceptionHandler.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RestAccessDeniedHandler implements AccessDeniedHandler {

    private final ObjectMapper objectMapper;

    @Override
    public void handle(
            HttpServletRequest request, HttpServletResponse response, AccessDeniedException accessDeniedException)
            throws IOException {
        log.warn(
                "Access denied for {} {}: {}",
                request.getMethod(), request.getRequestURI(), accessDeniedException.getMessage());
        SecurityErrorResponseWriter.write(
                response,
                request,
                objectMapper,
                HttpStatus.FORBIDDEN,
                "You do not have permission to perform this action");
    }
}
