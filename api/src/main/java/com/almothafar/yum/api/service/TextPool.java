package com.almothafar.yum.api.service;

import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The jokes, or the trivia, the api fetched from Spoonacular in the last hour, so that past the {@link FetchLimit} or below the {@link QuotaReserve} it
 * can answer one of them instead of the fallback text.
 * <p>
 * Spoonacular's terms (https://spoonacular.com/food-api/terms, "Prohibitions", last updated April 16, 2026) forbid storing what its API provides, except
 * that "With prior written permission from spoonacular, you may cache user-requested data to improve performance" "(for a maximum of 1 hour)". The FAQ
 * on its pricing page (https://spoonacular.com/food-api/pricing, "Can I cache data?") gives the same sentence without the permission condition, and
 * the api relies on the FAQ, as issue #148 records: the permission was asked for and never answered. This pool is such a cache, even though a restart
 * empties it. So it keeps each text for at most an hour, in memory only, and {@link PoolProperties} can switch it off. Don't keep a text longer, which
 * both forbid.
 * <p>
 * An entry is never answered once its hour has passed, and is dropped at the next request for its kind. The fetch limit bounds how many entries it holds.
 */
final class TextPool {
    // The longest Spoonacular's terms and FAQ let the api keep what it fetched.
    static final Duration KEEP_FOR = Duration.ofHours(1);

    private final boolean enabled;
    private final InstantSource time;
    // Each text and when the api last fetched it: a text fetched again keeps its place for another hour.
    private final Map<String, Instant> fetchedAt = new HashMap<>();

    /**
     * @param enabled whether the pool keeps anything; switched off, it keeps nothing and so never has a text to answer
     * @param time    the time the hour is counted in
     */
    TextPool(boolean enabled, InstantSource time) {
        this.enabled = enabled;
        this.time = time;
    }

    /**
     * Keeps a text the api just fetched from Spoonacular and answered, for the next hour.
     *
     * @param text the text, as the api answered it
     */
    synchronized void keep(String text) {
        if (!enabled) {
            return;
        }

        final Instant now = time.instant();
        dropExpired(now);
        fetchedAt.put(text, now);
    }

    /**
     * @return one of the texts fetched in the last hour, picked at random, or nothing when there is none
     */
    synchronized Optional<String> pick() {
        dropExpired(time.instant());
        if (fetchedAt.isEmpty()) {
            return Optional.empty();
        }

        final List<String> texts = List.copyOf(fetchedAt.keySet());
        return Optional.of(texts.get(ThreadLocalRandom.current().nextInt(texts.size())));
    }

    // A text whose hour has passed, to the instant, is gone.
    private void dropExpired(Instant now) {
        fetchedAt.values().removeIf(fetched -> !now.isBefore(fetched.plus(KEEP_FOR)));
    }
}
