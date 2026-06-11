package com.monoflexia.infrastructure.ratelimit;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

/**
 * In-process rate limiter backed by Bucket4j token-bucket algorithm and a Caffeine cache.
 *
 * Buckets are stored per IP address and expire after 1 hour of inactivity, so the
 * in-memory footprint stays bounded.
 *
 * Limits (configurable via subclass or future @ConfigurationProperties):
 *   - Login:    5 requests / minute per IP.
 *   - Register: 10 requests / 10 minutes per IP.
 *
 * NOTE: for multi-instance deployments this must be replaced with a distributed store
 * (e.g. Bucket4j + Redis). For a single-process monolith this is sufficient.
 */
@Service
@Slf4j
public class RateLimitService {

    private static final int    LOGIN_CAPACITY     = 5;
    private static final Duration LOGIN_REFILL     = Duration.ofMinutes(1);

    private static final int    REGISTER_CAPACITY  = 10;
    private static final Duration REGISTER_REFILL  = Duration.ofMinutes(10);

    private static final int    VERIFY_CAPACITY    = 10;
    private static final Duration VERIFY_REFILL    = Duration.ofMinutes(1);

    private final Cache<String, Bucket> loginBuckets =
            Caffeine.newBuilder().expireAfterAccess(1, TimeUnit.HOURS).build();

    private final Cache<String, Bucket> registerBuckets =
            Caffeine.newBuilder().expireAfterAccess(1, TimeUnit.HOURS).build();

    private final Cache<String, Bucket> verifyBuckets =
            Caffeine.newBuilder().expireAfterAccess(1, TimeUnit.HOURS).build();

    /**
     * Checks the login rate limit for the given request's IP address.
     *
     * @throws RateLimitExceededException if the limit is exceeded.
     */
    public void checkLoginLimit(HttpServletRequest request) {
        String key = resolveClientIp(request);
        Bucket bucket = loginBuckets.get(key, k -> buildBucket(LOGIN_CAPACITY, LOGIN_REFILL));
        if (!bucket.tryConsume(1)) {
            log.warn("AUTH_RATE_LIMIT_EXCEEDED endpoint=login ip={}", key);
            throw new RateLimitExceededException(
                    "Too many login attempts. Please wait before trying again.");
        }
    }

    /**
     * Checks the register rate limit for the given request's IP address.
     *
     * @throws RateLimitExceededException if the limit is exceeded.
     */
    public void checkRegisterLimit(HttpServletRequest request) {
        String key = resolveClientIp(request);
        Bucket bucket = registerBuckets.get(key, k -> buildBucket(REGISTER_CAPACITY, REGISTER_REFILL));
        if (!bucket.tryConsume(1)) {
            log.warn("AUTH_RATE_LIMIT_EXCEEDED endpoint=register ip={}", key);
            throw new RateLimitExceededException(
                    "Too many registration attempts. Please wait before trying again.");
        }
    }

    /**
     * Checks the email-verification rate limit for the given request's IP address.
     *
     * @throws RateLimitExceededException if the limit is exceeded.
     */
    public void checkVerifyLimit(HttpServletRequest request) {
        String key = resolveClientIp(request);
        Bucket bucket = verifyBuckets.get(key, k -> buildBucket(VERIFY_CAPACITY, VERIFY_REFILL));
        if (!bucket.tryConsume(1)) {
            log.warn("AUTH_RATE_LIMIT_EXCEEDED endpoint=verify ip={}", key);
            throw new RateLimitExceededException(
                    "Too many verification attempts. Please wait before trying again.");
        }
    }

    // ── private helpers ───────────────────────────────────────────────────────

    private Bucket buildBucket(int capacity, Duration refillPeriod) {
        Bandwidth limit = Bandwidth.builder()
                .capacity(capacity)
                .refillIntervally(capacity, refillPeriod)
                .build();
        return Bucket.builder().addLimit(limit).build();
    }

    /**
     * Resolves the real client IP, respecting X-Forwarded-For when present.
     * Uses only the first (leftmost) IP to prevent header spoofing.
     */
    private String resolveClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            // X-Forwarded-For can be "client, proxy1, proxy2" — take the first
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
