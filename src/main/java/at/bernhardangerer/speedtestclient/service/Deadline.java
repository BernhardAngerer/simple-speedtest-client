package at.bernhardangerer.speedtestclient.service;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

record Deadline(long startNanos, long timeoutNanos) {
    static Deadline after(final Duration duration) {
        return new Deadline(System.nanoTime(), duration.toNanos());
    }

    static Deadline fromEpochMillis(final long timeoutTime) {
        if (timeoutTime <= 0) {
            return after(AbstractHttpClient.REQUEST_TIMEOUT);
        }
        final long remainingMillis = Math.max(0, timeoutTime - System.currentTimeMillis());
        return new Deadline(System.nanoTime(), TimeUnit.MILLISECONDS.toNanos(remainingMillis));
    }

    long elapsedNanos() {
        return System.nanoTime() - startNanos;
    }

    long remainingNanos() {
        return Math.max(0, timeoutNanos - elapsedNanos());
    }
}
