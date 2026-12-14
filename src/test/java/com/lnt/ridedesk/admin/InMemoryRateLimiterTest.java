package com.lnt.ridedesk.admin;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InMemoryRateLimiterTest {

    @Test
    void enforcesConfiguredLimitPerKeyAndWindow() {
        InMemoryRateLimiter limiter = new InMemoryRateLimiter();

        assertTrue(limiter.allow("client-a", 2, Duration.ofMinutes(1)));
        assertTrue(limiter.allow("client-a", 2, Duration.ofMinutes(1)));
        assertFalse(limiter.allow("client-a", 2, Duration.ofMinutes(1)));
        assertTrue(limiter.allow("client-b", 2, Duration.ofMinutes(1)));
    }

    @Test
    void expiresHitsAfterTheirWindow() {
        InMemoryRateLimiter limiter = new InMemoryRateLimiter();

        assertTrue(limiter.allow("short-window", 1, Duration.ZERO));
        assertTrue(limiter.allow("short-window", 1, Duration.ZERO));
    }
}
