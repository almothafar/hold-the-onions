package com.almothafar.yum.api.service;

import com.github.benmanes.caffeine.cache.Scheduler;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

import static com.almothafar.yum.api.client.SpoonacularTerms.KEEP_AT_MOST;
import static org.assertj.core.api.Assertions.assertThat;

// MiscServiceImpUnitTest checks what the api answers from the pool; this checks how long the pool keeps a text. The time is the test's own, the pool
// drops texts on the test's thread, and what it schedules runs only when a test runs it, except in the one test of the pool the api builds.
class TextPoolUnitTest {

    private static final Instant START = Instant.parse("2026-11-27T10:00:00Z");

    // The time a text's age is counted in: it stands still unless a test moves it.
    private Instant now = START;

    // What the pool asked to run later, to drop texts whose time is up.
    private final List<Runnable> scheduled = new ArrayList<>();

    private final TextPool pool = pool(true);

    private TextPool pool(boolean enabled) {
        final Scheduler scheduler = (executor, task, delay, unit) -> {
            scheduled.add(() -> executor.execute(task));
            return new CompletableFuture<>();
        };

        return new TextPool(enabled, KEEP_AT_MOST, () -> now, scheduler, Runnable::run);
    }

    @Test
    void aTextIsKeptUntilItsTimeIsUpToTheInstant() {
        pool.keep("Honey never spoils.");

        now = START.plus(KEEP_AT_MOST).minusNanos(1);
        assertThat(pool.pick()).contains("Honey never spoils.");
        now = START.plus(KEEP_AT_MOST);
        assertThat(pool.pick()).isEmpty();
    }

    @Test
    void eachTextIsDroppedOnceItsOwnTimeIsUp() {
        pool.keep("Honey never spoils.");
        now = START.plus(Duration.ofMinutes(30));
        pool.keep("Carrots were once purple.");

        now = START.plus(KEEP_AT_MOST);
        assertThat(pickedTexts()).containsExactly("Carrots were once purple.");
        now = START.plus(Duration.ofMinutes(30)).plus(KEEP_AT_MOST);
        assertThat(pool.pick()).isEmpty();
    }

    // Spoonacular gave it again, so its time starts again.
    @Test
    void aTextFetchedAgainIsKeptAsLongAgain() {
        pool.keep("Honey never spoils.");
        now = START.plus(Duration.ofMinutes(30));
        pool.keep("Honey never spoils.");

        now = START.plus(Duration.ofMinutes(30)).plus(KEEP_AT_MOST).minusNanos(1);
        assertThat(pool.pick()).contains("Honey never spoils.");
        now = START.plus(Duration.ofMinutes(30)).plus(KEEP_AT_MOST);
        assertThat(pool.pick()).isEmpty();
    }

    // Spoonacular's terms say a cache must be deleted after an hour, not only left unread.
    @Test
    void aTextIsDroppedOnceItsTimeIsUpWhenNothingAsksForAnything() {
        pool.keep("Honey never spoils.");
        now = START.plus(KEEP_AT_MOST);
        assertThat(pool.textsHeld()).isOne();

        scheduled.forEach(Runnable::run);

        assertThat(pool.textsHeld()).isZero();
    }

    // The pool the api builds, with the system's scheduler and the time it really takes: a second or so for a text kept for 50 milliseconds, since
    // Caffeine waits at least about a second between drops.
    @Test
    void thePoolTheApiBuildsDropsATextOnceItsTimeIsUpWhenNothingAsksForAnything() throws InterruptedException {
        final TextPool built = new TextPool(true, Duration.ofMillis(50), InstantSource.system());
        built.keep("Honey never spoils.");
        assertThat(built.textsHeld()).isOne();

        final long giveUpAt = System.nanoTime() + Duration.ofSeconds(10).toNanos();
        while (built.textsHeld() > 0 && System.nanoTime() < giveUpAt) {
            Thread.sleep(20);
        }

        assertThat(built.textsHeld()).isZero();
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
        final TextPool switchedOff = pool(false);

        switchedOff.keep("Honey never spoils.");

        assertThat(switchedOff.pick()).isEmpty();
        assertThat(switchedOff.textsHeld()).isZero();
    }

    private Set<String> pickedTexts() {
        final Set<String> picked = new HashSet<>();
        IntStream.range(0, 200).forEach(pickNo -> pool.pick().ifPresent(picked::add));
        return picked;
    }
}
