package com.msmeerp.erp.web;

import org.springframework.http.HttpStatus;

/**
 * A deliberate, expected rejection raised by service-layer business rules
 * (e.g. "PIN locked out", "QR token already used", "blocked by an open
 * attendance exception") - as opposed to an unanticipated failure. Carries
 * its own HttpStatus so GlobalExceptionHandler can map it to the right 4xx
 * instead of everything falling through to the generic 500 handler.
 *
 * Lives in `web`, not in any one module's package, so any future module can
 * reuse it the same way AttendanceService does, without web depending on
 * that module.
 */
public class DomainException extends RuntimeException {

    private final HttpStatus status;

    public DomainException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
