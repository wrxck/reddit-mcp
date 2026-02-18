package com.reddit.mcp;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentLinkedDeque;

final class RateLimiter {

    private final int maxPerMinute;
    private final ConcurrentLinkedDeque<Instant> timestamps = new ConcurrentLinkedDeque<>();

    private volatile int serverRemaining = -1;
    private volatile Instant serverResetAt = null;

    RateLimiter(int maxPerMinute) {
        this.maxPerMinute = maxPerMinute;
    }

    RateLimiter() {
        this(55);
    }

    void checkAndRecord() {
        if (serverRemaining >= 0 && serverRemaining < 5 && serverResetAt != null) {
            long waitMs = Duration.between(Instant.now(), serverResetAt).toMillis();
            if (waitMs > 0 && waitMs < 120_000) {
                try {
                    Thread.sleep(waitMs + 100);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new RateLimitExceededException("Interrupted while waiting for rate limit reset");
                }
            }
        }

        Instant now = Instant.now();
        purgeOld(now);

        long lastMinute = timestamps.stream()
                .filter(t -> Duration.between(t, now).toSeconds() < 60)
                .count();
        if (lastMinute >= maxPerMinute) {
            throw new RateLimitExceededException(
                    "Rate limit exceeded: %d requests in the last minute (max %d). Wait before retrying."
                            .formatted(lastMinute, maxPerMinute));
        }

        timestamps.addLast(now);
    }

    void updateFromHeaders(String remainingHeader, String resetHeader) {
        try {
            if (remainingHeader != null) {
                serverRemaining = (int) Double.parseDouble(remainingHeader);
            }
            if (resetHeader != null) {
                int resetSeconds = (int) Double.parseDouble(resetHeader);
                serverResetAt = Instant.now().plusSeconds(resetSeconds);
            }
        } catch (NumberFormatException ignored) {}
    }

    private void purgeOld(Instant now) {
        while (!timestamps.isEmpty()) {
            Instant oldest = timestamps.peekFirst();
            if (oldest != null && Duration.between(oldest, now).toSeconds() >= 60) {
                timestamps.pollFirst();
            } else {
                break;
            }
        }
    }

    int getRequestCountLastMinute() {
        Instant now = Instant.now();
        purgeOld(now);
        return (int) timestamps.stream()
                .filter(t -> Duration.between(t, now).toSeconds() < 60)
                .count();
    }

    static final class RateLimitExceededException extends RuntimeException {
        RateLimitExceededException(String message) {
            super(message);
        }
    }
}
