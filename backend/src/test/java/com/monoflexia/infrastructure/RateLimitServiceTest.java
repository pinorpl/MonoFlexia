package com.monoflexia.infrastructure;

import com.monoflexia.infrastructure.ratelimit.RateLimitExceededException;
import com.monoflexia.infrastructure.ratelimit.RateLimitService;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit tests for RateLimitService.
 *
 * Each test creates a fresh service instance so bucket state does not bleed between tests.
 */
class RateLimitServiceTest {

    private RateLimitService rateLimitService;
    private HttpServletRequest request;

    @BeforeEach
    void setUp() {
        rateLimitService = new RateLimitService();
        request = mock(HttpServletRequest.class);
        when(request.getRemoteAddr()).thenReturn("127.0.0.1");
        when(request.getHeader("X-Forwarded-For")).thenReturn(null);
    }

    @Test
    void checkLoginLimit_allowsRequestsWithinLimit() {
        // login limit is 5 per minute — first 5 should pass
        for (int i = 0; i < 5; i++) {
            assertThatCode(() -> rateLimitService.checkLoginLimit(request))
                    .doesNotThrowAnyException();
        }
    }

    @Test
    void checkLoginLimit_blocksAfterLimitExceeded() {
        // exhaust the 5-token bucket
        for (int i = 0; i < 5; i++) {
            rateLimitService.checkLoginLimit(request);
        }
        // 6th request must be blocked
        assertThatThrownBy(() -> rateLimitService.checkLoginLimit(request))
                .isInstanceOf(RateLimitExceededException.class)
                .hasMessageContaining("Too many login attempts");
    }

    @Test
    void checkRegisterLimit_allowsRequestsWithinLimit() {
        // register limit is 10 per 10 minutes
        for (int i = 0; i < 10; i++) {
            assertThatCode(() -> rateLimitService.checkRegisterLimit(request))
                    .doesNotThrowAnyException();
        }
    }

    @Test
    void checkRegisterLimit_blocksAfterLimitExceeded() {
        for (int i = 0; i < 10; i++) {
            rateLimitService.checkRegisterLimit(request);
        }
        assertThatThrownBy(() -> rateLimitService.checkRegisterLimit(request))
                .isInstanceOf(RateLimitExceededException.class)
                .hasMessageContaining("Too many registration attempts");
    }

    @Test
    void checkLoginLimit_tracksLimitsPerIp() {
        // IP "10.0.0.1" exhausts its bucket
        HttpServletRequest ip1 = mock(HttpServletRequest.class);
        when(ip1.getRemoteAddr()).thenReturn("10.0.0.1");
        when(ip1.getHeader("X-Forwarded-For")).thenReturn(null);

        HttpServletRequest ip2 = mock(HttpServletRequest.class);
        when(ip2.getRemoteAddr()).thenReturn("10.0.0.2");
        when(ip2.getHeader("X-Forwarded-For")).thenReturn(null);

        for (int i = 0; i < 5; i++) {
            rateLimitService.checkLoginLimit(ip1);
        }

        // ip1 is exhausted
        assertThatThrownBy(() -> rateLimitService.checkLoginLimit(ip1))
                .isInstanceOf(RateLimitExceededException.class);

        // ip2 still has its own fresh bucket
        assertThatCode(() -> rateLimitService.checkLoginLimit(ip2))
                .doesNotThrowAnyException();
    }

    @Test
    void checkLoginLimit_respectsXForwardedFor() {
        when(request.getHeader("X-Forwarded-For")).thenReturn("203.0.113.5, 10.0.0.1");

        for (int i = 0; i < 5; i++) {
            rateLimitService.checkLoginLimit(request);
        }

        // A new request from the same real IP (same X-Forwarded-For leftmost) is blocked
        assertThatThrownBy(() -> rateLimitService.checkLoginLimit(request))
                .isInstanceOf(RateLimitExceededException.class);
    }
}
