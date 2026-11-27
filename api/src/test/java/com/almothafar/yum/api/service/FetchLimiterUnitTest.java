package com.almothafar.yum.api.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

// The limit for all callers at once, in a time the test moves.
@ExtendWith(OutputCaptureExtension.class)
class FetchLimiterUnitTest {

    private static final Instant START = Instant.parse("2026-11-27T10:00:00Z");

    private Instant now = START;

    private final FetchLimiter twoAnHour = new FetchLimiter("jokes", new FetchLimit(2, Duration.ofHours(1)), () -> now);

    @Test
    void callsUpToTheLimitGoAndTheNextOneDoesNot() {
        assertThat(twoAnHour.tryAcquire()).isTrue();
        assertThat(twoAnHour.tryAcquire()).isTrue();
        assertThat(twoAnHour.tryAcquire()).isFalse();
    }

    // The limit holds in any hour, not per hour of the clock: the first call counts until 11:00, the second until 11:30.
    @Test
    void aCallCountsUntilItsPeriodHasPassed() {
        twoAnHour.tryAcquire();
        now = START.plus(Duration.ofMinutes(30));
        twoAnHour.tryAcquire();

        now = START.plus(Duration.ofMinutes(59));
        assertThat(twoAnHour.tryAcquire()).isFalse();
        now = START.plus(Duration.ofHours(1));
        assertThat(twoAnHour.tryAcquire()).isTrue();
        assertThat(twoAnHour.tryAcquire()).isFalse();
    }

    // Counted, a refused call would push the next one back by a whole period.
    @Test
    void aRefusedCallDoesNotCount() {
        final FetchLimiter oneAnHour = new FetchLimiter("trivia", new FetchLimit(1, Duration.ofHours(1)), () -> now);
        oneAnHour.tryAcquire();
        now = START.plus(Duration.ofMinutes(30));
        assertThat(oneAnHour.tryAcquire()).isFalse();

        now = START.plus(Duration.ofHours(1));
        assertThat(oneAnHour.tryAcquire()).isTrue();
    }

    // A script that keeps asking past the limit adds one line to the log, not one per request.
    @Test
    void aStretchOfRefusedCallsLogsOnce(CapturedOutput output) {
        twoAnHour.tryAcquire();
        twoAnHour.tryAcquire();
        twoAnHour.tryAcquire();
        twoAnHour.tryAcquire();
        assertThat(output).containsOnlyOnce("Asked Spoonacular for jokes 2 times in PT1H, its limit; the next call can go at 2026-11-27T11:00:00Z");

        now = START.plus(Duration.ofMinutes(90));
        twoAnHour.tryAcquire();
        twoAnHour.tryAcquire();
        twoAnHour.tryAcquire();
        twoAnHour.tryAcquire();
        assertThat(output).containsOnlyOnce("Asked Spoonacular for jokes 2 times in PT1H, its limit; the next call can go at 2026-11-27T12:30:00Z");
    }
}
