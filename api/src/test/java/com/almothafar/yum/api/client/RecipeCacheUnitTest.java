package com.almothafar.yum.api.client;

import com.almothafar.yum.api.common.TestRecipeCache;

import com.github.benmanes.caffeine.cache.Scheduler;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.util.unit.DataSize;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

import static java.util.Objects.isNull;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// SpoonacularClientUnitTest checks which calls go through the recipe cache; this checks what it keeps and for how long. The time is the test's own, the
// cache drops answers on the test's thread, and what it schedules runs only when a test runs it, except in the one test of the cache the api builds.
class RecipeCacheUnitTest {

    private static final URI SEARCH = URI.create("https://api.spoonacular.com/recipes/complexSearch?offset=0&number=12&query=honey");
    private static final URI NEXT_PAGE = URI.create("https://api.spoonacular.com/recipes/complexSearch?offset=12&number=12&query=honey");
    private static final Duration KEEP_FOR = TestRecipeCache.SHIPPED.keepFor();

    // The time an answer's age is counted in: it stands still unless a test moves it.
    private long nanos;

    // What the cache asked to run later, to drop answers whose time is up.
    private final List<Runnable> scheduled = new ArrayList<>();

    // The calls that reached Spoonacular.
    private int calls;

    private final RecipeCache cache = cache(TestRecipeCache.SHIPPED);

    private RecipeCache cache(RecipeCacheProperties properties) {
        final Scheduler scheduler = (executor, task, delay, unit) -> {
            scheduled.add(() -> executor.execute(task));
            return new CompletableFuture<>();
        };

        return new RecipeCache(properties, () -> nanos, scheduler, Runnable::run);
    }

    // Spoonacular answering with this text, counted.
    private Supplier<byte[]> spoonacular(String answer) {
        return () -> {
            calls++;
            return answer.getBytes(StandardCharsets.UTF_8);
        };
    }

    // Reads an answer as text, as the client reads one into recipes.
    private static String text(byte[] answer) {
        return isNull(answer) ? null : new String(answer, StandardCharsets.UTF_8);
    }

    @Test
    void theSameRequestIsAnsweredWithWhatWasKept() {
        assertThat(cache.answer(SEARCH, spoonacular("first"), RecipeCacheUnitTest::text)).isEqualTo("first");
        assertThat(cache.answer(SEARCH, spoonacular("second"), RecipeCacheUnitTest::text)).isEqualTo("first");
        assertThat(calls).isOne();
    }

    @Test
    void anotherRequestAsksSpoonacular() {
        assertThat(cache.answer(SEARCH, spoonacular("first page"), RecipeCacheUnitTest::text)).isEqualTo("first page");
        assertThat(cache.answer(NEXT_PAGE, spoonacular("second page"), RecipeCacheUnitTest::text)).isEqualTo("second page");
        assertThat(calls).isEqualTo(2);
    }

    @Test
    void anAnswerIsKeptUntilItsTimeIsUpToTheInstant() {
        cache.answer(SEARCH, spoonacular("first"), RecipeCacheUnitTest::text);

        nanos += KEEP_FOR.toNanos() - 1;
        assertThat(cache.answer(SEARCH, spoonacular("second"), RecipeCacheUnitTest::text)).isEqualTo("first");

        nanos += 1;
        assertThat(cache.answer(SEARCH, spoonacular("second"), RecipeCacheUnitTest::text)).isEqualTo("second");
        assertThat(calls).isEqualTo(2);
    }

    // Spoonacular's terms say a cache must be deleted after an hour, not only left unread.
    @Test
    void anAnswerIsDroppedOnceItsTimeIsUpWhenNothingAsksForAnything() {
        cache.answer(SEARCH, spoonacular("first"), RecipeCacheUnitTest::text);
        nanos += KEEP_FOR.toNanos();
        assertThat(cache.answersHeld()).isOne();

        scheduled.forEach(Runnable::run);

        assertThat(cache.answersHeld()).isZero();
    }

    // The cache the api builds, with the system's scheduler and the time it really takes: a second or so for an answer kept for 50 milliseconds, since
    // Caffeine waits at least about a second between drops.
    @Test
    void theCacheTheApiBuildsDropsAnAnswerOnceItsTimeIsUpWhenNothingAsksForAnything() throws InterruptedException {
        final RecipeCache built = new RecipeCache(new RecipeCacheProperties(true, Duration.ofMillis(50), DataSize.ofMegabytes(32)));
        built.answer(SEARCH, spoonacular("first"), RecipeCacheUnitTest::text);
        assertThat(built.answersHeld()).isOne();

        final long giveUpAt = System.nanoTime() + Duration.ofSeconds(10).toNanos();
        while (built.answersHeld() > 0 && System.nanoTime() < giveUpAt) {
            Thread.sleep(20);
        }

        assertThat(built.answersHeld()).isZero();
    }

    @Test
    void aCallThatFailsKeepsNothing() {
        final ResponseStatusException failure = new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Spoonacular answered 500");

        assertThatThrownBy(() -> cache.answer(SEARCH, () -> {
            throw failure;
        }, RecipeCacheUnitTest::text)).isSameAs(failure);
        assertThat(cache.answer(SEARCH, spoonacular("first"), RecipeCacheUnitTest::text)).isEqualTo("first");
        assertThat(calls).isOne();
    }

    @Test
    void anAnswerWithoutABodyIsNotKept() {
        assertThat(cache.answer(SEARCH, () -> null, RecipeCacheUnitTest::text)).isNull();
        assertThat(cache.answer(SEARCH, spoonacular("first"), RecipeCacheUnitTest::text)).isEqualTo("first");
    }

    // Kept, an answer the client can't read would be a failure for every caller, until its time is up, without asking Spoonacular.
    @Test
    void anAnswerTheClientCannotReadIsNotKept() {
        final IllegalArgumentException unreadable = new IllegalArgumentException("Unexpected character '<'");

        assertThatThrownBy(() -> cache.answer(SEARCH, spoonacular("<html>"), answer -> {
            throw unreadable;
        })).isSameAs(unreadable);
        assertThat(cache.answer(SEARCH, spoonacular("first"), RecipeCacheUnitTest::text)).isEqualTo("first");
        assertThat(calls).isEqualTo(2);
    }

    @Test
    void anAnswerHeavierThanTheMaxSizeIsNotKept() {
        final RecipeCache small = cache(new RecipeCacheProperties(true, KEEP_FOR, DataSize.ofBytes(4)));

        assertThat(small.answer(SEARCH, spoonacular("first"), RecipeCacheUnitTest::text)).isEqualTo("first");
        assertThat(small.answer(SEARCH, spoonacular("again"), RecipeCacheUnitTest::text)).isEqualTo("again");
        assertThat(calls).isEqualTo(2);
    }

    @Test
    void switchedOffItAsksSpoonacularEveryTime() {
        final RecipeCache off = cache(new RecipeCacheProperties(false, KEEP_FOR, DataSize.ofMegabytes(32)));

        assertThat(off.answer(SEARCH, spoonacular("first"), RecipeCacheUnitTest::text)).isEqualTo("first");
        assertThat(off.answer(SEARCH, spoonacular("second"), RecipeCacheUnitTest::text)).isEqualTo("second");
        assertThat(off.answersHeld()).isZero();
    }
}
