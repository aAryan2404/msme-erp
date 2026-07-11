package com.msmeerp.erp.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Gives every request a correlation id, and puts it in both the response
 * (so a caller can report it back to support) and MDC (so every log line
 * this thread emits while handling the request - including ones from
 * completely unrelated classes - carries it automatically via the
 * logback pattern in logback-spring.xml). Runs first in the chain, ahead
 * of JwtAuthenticationFilter, so it's available for auth-failure logging
 * too.
 *
 * Accepts a caller-supplied X-Request-Id (useful when a request already
 * carries one from an upstream gateway/load balancer) but always falls
 * back to generating one - this header is never trusted for anything
 * beyond log correlation, so an untrusted/forged value here is harmless.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestIdFilter extends OncePerRequestFilter {

    public static final String REQUEST_ID_HEADER = "X-Request-Id";
    public static final String MDC_KEY = "requestId";

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String incoming = request.getHeader(REQUEST_ID_HEADER);
        String requestId = (incoming == null || incoming.isBlank()) ? UUID.randomUUID().toString() : incoming;
        try {
            MDC.put(MDC_KEY, requestId);
            response.setHeader(REQUEST_ID_HEADER, requestId);
            filterChain.doFilter(request, response);
        } finally {
            MDC.remove(MDC_KEY);
        }
    }
}
