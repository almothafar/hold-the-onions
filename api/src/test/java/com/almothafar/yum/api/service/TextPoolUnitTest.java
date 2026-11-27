package com.almothafar.yum.api.service;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

// MiscServiceImpUnitTest checks what the api answers from the pool; this checks how long the pool keeps a text.
class TextPoolUnitTest {

    private static final Instant START = Instant.parse("2026-11-27T10:00:00Z");

    // The time the hour counts in: it stands still unless a test moves it.
    private Instant now = START;

    private final TextPool pool = new TextPool(true, () -> now);

    @Test
    void aTextIsKeptForAnHourToTheInstant() {
        pool.keep("Honey never spoils.");

        now = START.plus(TextPool.KEEP_FOR).minusNanos(1);
        assertThat(pool.pick()).contains("Honey never spoils.");
        now = START.plus(TextPool.KEEP_FOR);
        assertThat(pool.pick()).isEmpty();
    }

    @Test
    void eachTextIsDroppedAnHourAfterItWasFetched() {
        pool.keep("Honey never spoils.");
        now = START.plus(Duration.ofMinutes(30));
        pool.keep("Carrots were once purple.");

        now = START.plus(TextPool.KEEP_FOR);
        assertThat(pickedTexts()).containsExactly("Carrots were once purple.");
        now = START.plus(Duration.ofMinutes(90));
        assertThat(pool.pick()).isEmpty();
    }

    // Spoonacular gave it again, so its hour starts again.
    @Test
    void aTextFetchedAgainIsKeptForAnotherHour() {
        pool.keep("Honey never spoils.");
        now = START.plus(Duration.ofMinutes(30));
        pool.keep("Honey never spoils.");

        now = START.plus(Duration.ofMinutes(89));
        assertThat(pool.pick()).contains("Honey never spoils.");
        now = START.plus(Duration.ofMinutes(90));
        assertThat(pool.pick()).isEmpty();
    }

    // Picked at random, so in 200 picks each of three texts comes up: the odds that one doesn't are about 3 * (2/3)^200, below 10^-34.
    @Test
    void pickAnswersAnyOfTheTextsItKeeps() {
        pool.keep("Honey never spoils.");
        pool.keep("Carrots were once purple.");
        pool.keep("Bananas are berries.");

        assertThat(pickedTexts()).containsExactlyInAnyOrder("Honey never spoils.", "Carrots were once purple.", "Bananas are berries.");
    }

    @Test
    void anEmptyPoolHasNothingToPick() {
        assertThat(pool.pick()).isEmpty();
    }

    @Test
    void aSwitchedOffPoolKeepsNothing() {
        final TextPool switchedOff = new TextPool(false, () -> now);

        switchedOff.keep("Honey never spoils.");

        assertThat(switchedOff.pick()).isEmpty();
    }

    private Set<String> pickedTexts() {
        final Set<String> picked = new HashSet<>();
        IntStream.range(0, 200).forEach(pickNo -> pool.pick().ifPresent(picked::add));
        return picked;
    }
}
