package com.almothafar.yum.api.service;

import com.almothafar.yum.api.client.UnchargedSpoonacularFailureException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.http.HttpStatus.BAD_GATEWAY;
import static org.springframework.http.HttpStatus.GATEWAY_TIMEOUT;

// The limit for all callers at once, in a time the test moves.
@ExtendWith(OutputCaptureExtension.class)
class FetchLimiterUnitTest {

    private static final Instant START = Instant.parse("2026-11-27T10:00:00Z");

    private Instant now = START;

    private final FetchLimiter twoAnHour = new FetchLimiter("jokes", new FetchLimit(2, Duration.ofHours(1)), () -> now);
    private final FetchLimiter oneAnHour = new FetchLimiter("trivia", new FetchLimit(1, Duration.ofHours(1)), () -> now);

    @Test
    void callsUpToTheLimitGoAndTheNextOneDoesNot() {
        assertThat(goes(twoAnHour)).isTrue();
        assertThat(goes(twoAnHour)).isTrue();
        assertThat(goes(twoAnHour)).isFalse();
    }

    @Test
    void aCallAnswersItsTextAndARefusedOneNothing() {
        assertThat(oneAnHour.fetch(() -> Optional.of("Honey never spoils."))).contains("Honey never spoils.");
        assertThat(oneAnHour.fetch(() -> Optional.of("Honey never spoils."))).isEmpty();
    }

    // The limit holds in any hour, not per hour of the clock: the first call counts until 11:00, the second until 11:30.
    @Test
    void aCallCountsUntilItsPeriodHasPassed() {
        goes(twoAnHour);
        now = START.plus(Duration.ofMinutes(30));
        goes(twoAnHour);

        now = START.plus(Duration.ofMinutes(59));
        assertThat(goes(twoAnHour)).isFalse();
        now = START.plus(Duration.ofHours(1));
        assertThat(goes(twoAnHour)).isTrue();
        assertThat(goes(twoAnHour)).isFalse();
    }

    // Counted, a refused call would push the next one back by a whole period.
    @Test
    void aRefusedCallDoesNotCount() {
        goes(oneAnHour);
        now = START.plus(Duration.ofMinutes(30));
        assertThat(goes(oneAnHour)).isFalse();

        now = START.plus(Duration.ofHours(1));
        assertThat(goes(oneAnHour)).isTrue();
    }

    @Test
    void aCallSpoonacularChargesNothingForDoesNotCount() {
        assertThatThrownBy(() -> oneAnHour.fetch(() -> {
            throw new UnchargedSpoonacularFailureException(BAD_GATEWAY, "Spoonacular answered 500");
        })).isInstanceOf(UnchargedSpoonacularFailureException.class);

        assertThat(goes(oneAnHour)).isTrue();
    }

    // Spoonacular may have charged for a call it never answered.
    @Test
    void aCallThatGetsNoAnswerStillCounts() {
        assertThatThrownBy(() -> oneAnHour.fetch(() -> {
            throw new ResponseStatusException(GATEWAY_TIMEOUT, "Spoonacular didn't answer in time");
        })).isInstanceOf(ResponseStatusException.class);

        assertThat(goes(oneAnHour)).isFalse();
    }

    // Another caller's call goes at 10:30 while Spoonacular answers the one made at 10:00. That one takes back its own place, so at 11:00 the 10:30
    // call still counts and leaves room for one call, not two.
    @Test
    void aCallSpoonacularChargesNothingForGivesBackItsOwnPlace() {
        assertThatThrownBy(() -> twoAnHour.fetch(() -> {
            now = START.plus(Duration.ofMinutes(30));
            goes(twoAnHour);
            throw new UnchargedSpoonacularFailureException(BAD_GATEWAY, "Spoonacular answered 500");
        })).isInstanceOf(UnchargedSpoonacularFailureException.class);

        now = START.plus(Duration.ofHours(1));
        assertThat(goes(twoAnHour)).isTrue();
        assertThat(goes(twoAnHour)).isFalse();
    }

    // A script that keeps asking past the limit adds one line to the log, not one per request.
    @Test
    void aStretchOfRefusedCallsLogsOnce(CapturedOutput output) {
        goes(twoAnHour);
        goes(twoAnHour);
        goes(twoAnHour);
        goes(twoAnHour);
        assertThat(output).containsOnlyOnce("Asked Spoonacular for jokes 2 times in PT1H, its limit; the next call can go at 2026-11-27T11:00:00Z");

        now = START.plus(Duration.ofMinutes(90));
        goes(twoAnHour);
        goes(twoAnHour);
        goes(twoAnHour);
        goes(twoAnHour);
        assertThat(output).containsOnlyOnce("Asked Spoonacular for jokes 2 times in PT1H, its limit; the next call can go at 2026-11-27T12:30:00Z");
    }

    // Whether the limiter lets the call through to Spoonacular.
    private static boolean goes(FetchLimiter limiter) {
        final AtomicBoolean called = new AtomicBoolean();
        limiter.fetch(() -> {
            called.set(true);
            return Optional.of("A food fact");
        });
        return called.get();
    }
}
