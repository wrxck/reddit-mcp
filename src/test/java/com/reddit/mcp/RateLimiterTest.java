package com.reddit.mcp;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RateLimiterTest {

    @Test
    void checkAndRecord_underLimit_succeeds() {
        var limiter = new RateLimiter(10);
        assertDoesNotThrow(limiter::checkAndRecord);
    }

    @Test
    void checkAndRecord_atLimit_throws() {
        var limiter = new RateLimiter(3);
        limiter.checkAndRecord();
        limiter.checkAndRecord();
        limiter.checkAndRecord();
        assertThrows(RateLimiter.RateLimitExceededException.class, limiter::checkAndRecord);
    }

    @Test
    void getRequestCountLastMinute_tracksAccurately() {
        var limiter = new RateLimiter(100);
        assertEquals(0, limiter.getRequestCountLastMinute());
        limiter.checkAndRecord();
        limiter.checkAndRecord();
        assertEquals(2, limiter.getRequestCountLastMinute());
    }

    @Test
    void updateFromHeaders_parsesValidValues() {
        var limiter = new RateLimiter(100);
        assertDoesNotThrow(() -> limiter.updateFromHeaders("45.0", "30"));
    }

    @Test
    void updateFromHeaders_handlesNull() {
        var limiter = new RateLimiter(100);
        assertDoesNotThrow(() -> limiter.updateFromHeaders(null, null));
    }

    @Test
    void updateFromHeaders_handlesInvalidValues() {
        var limiter = new RateLimiter(100);
        assertDoesNotThrow(() -> limiter.updateFromHeaders("not-a-number", "also-not"));
    }

    @Test
    void rateLimitExceededException_hasMessage() {
        var ex = new RateLimiter.RateLimitExceededException("test message");
        assertEquals("test message", ex.getMessage());
    }
}
