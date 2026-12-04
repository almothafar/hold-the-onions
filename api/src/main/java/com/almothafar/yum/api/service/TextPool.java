package com.almothafar.yum.api.service;

import com.almothafar.yum.api.client.SpoonacularTerms;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Scheduler;
import com.github.benmanes.caffeine.cache.Ticker;

import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Executor;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

import static java.util.Objects.isNull;
import static java.util.Objects.nonNull;

/**
 * The jokes, or the trivia, the api fetched from Spoonacular lately, so that past the {@link FetchLimit} or below the {@link QuotaReserve} it can
 * answer one of them instead of the fallback text.
 * <p>
 * This pool is a cache of what Spoonacular answered, even though a restart empties it, so it keeps each text in memory only, for as long as it is
 * told, which the api sets to {@link SpoonacularTerms#KEEP_AT_MOST}, and {@link PoolProperties} can switch it off; {@link SpoonacularTerms} says why.
 * A text is never answered once its time is up, and is dropped then even when nothing asks for anything. The fetch limit bounds how many texts it
 * holds.
 */
final class TextPool {
    // Each text the api fetched, until its time is up: a text fetched again keeps its place for as long again. Null when switched off.
    private final Cache<String, Boolean> texts;

    /**
     * @param enabled whether the pool keeps anything; switched off, it keeps nothing and so never has a text to answer
     * @param keepFor how long it keeps a text, at most {@link SpoonacularTerms#KEEP_AT_MOST}
     * @param time    the time a text's age is counted in
     */
    TextPool(boolean enabled, Duration keepFor, InstantSource time) {
        this(enabled, keepFor, time, Scheduler.systemScheduler(), ForkJoinPool.commonPool());
    }

    /**
     * @param enabled   whether the pool keeps anything; switched off, it keeps nothing and so never has a text to answer
     * @param keepFor   how long it keeps a text, at most {@link SpoonacularTerms#KEEP_AT_MOST}
     * @param time      the time a text's age is counted in
     * @param scheduler what drops a text once its time is up, when nothing asks for anything
     * @param executor  where it drops texts whose time is up
     */
    TextPool(boolean enabled, Duration keepFor, InstantSource time, Scheduler scheduler, Executor executor) {
        this.texts = enabled
                ? Caffeine.newBuilder().expireAfterWrite(keepFor).ticker(nanosOf(time)).scheduler(scheduler).executor(executor).build()
                : null;
    }

    /**
     * Keeps a text the api just fetched from Spoonacular and answered, for as long as the pool keeps each.
     *
     * @param text the text, as the api answered it
     */
    void keep(String text) {
        if (nonNull(texts)) {
            texts.put(text, Boolean.TRUE);
        }
    }

    /**
     * @return one of the texts whose time isn't up, picked at random, or nothing when there is none
     */
    Optional<String> pick() {
        if (isNull(texts)) {
            return Optional.empty();
        }

        // A copy of the texts whose time isn't up, to the instant: the cache's own view leaves out the others.
        final List<String> kept = List.copyOf(texts.asMap().keySet());
        if (kept.isEmpty()) {
            return Optional.empty();
        }

        return Optional.of(kept.get(ThreadLocalRandom.current().nextInt(kept.size())));
    }

    // How many texts it holds now, a text whose time is up but which nothing has dropped yet among them, for the tests.
    long textsHeld() {
        return isNull(texts) ? 0 : texts.estimatedSize();
    }

    // The api's time in nanoseconds, which Caffeine counts a text's age in, so that a text's time is up when the api's time says so.
    private static Ticker nanosOf(InstantSource time) {
        return () -> {
            final Instant now = time.instant();
            return TimeUnit.SECONDS.toNanos(now.getEpochSecond()) + now.getNano();
        };
    }
}
