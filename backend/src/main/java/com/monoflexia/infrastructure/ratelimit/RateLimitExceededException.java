package com.monoflexia.infrastructure.ratelimit;

/**
 * Thrown when a client exceeds the allowed request rate on a protected endpoint.
 * Mapped to HTTP 429 Too Many Requests by {@code GlobalExceptionHandler}.
 */
public class RateLimitExceededException extends RuntimeException {

    public RateLimitExceededException(String message) {
        super(message);
    }
}
