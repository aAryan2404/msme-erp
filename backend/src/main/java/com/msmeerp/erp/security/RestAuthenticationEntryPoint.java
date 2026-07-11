package com.msmeerp.erp.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

/**
 * Spring Security's default AuthenticationEntryPoint (when no HTTP Basic/
 * form-login is configured) is Http403ForbiddenEntryPoint - it returns
 * 403 for a request that is simply unauthenticated, which is the wrong
 * status code (403 should mean "I know who you are and you're still not
 * allowed"; 401 means "I don't know who you are"). This runs in the
 * security filter chain, BEFORE the DispatcherServlet, so
 * GlobalExceptionHandler never sees this case - it's handled here instead.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ObjectMapper objectMapper;

    @Override
    public void commence(
            HttpServletRequest request, HttpServletResponse response, AuthenticationException authException)
            throws IOException {
        log.warn(
                "Unauthenticated request to {} {}: {}",
                request.getMethod(), request.getRequestURI(), authException.getMessage());
        SecurityErrorResponseWriter.write(
                response,
                request,
                objectMapper,
                HttpStatus.UNAUTHORIZED,
                "Authentication is required to access this resource");
    }
}
