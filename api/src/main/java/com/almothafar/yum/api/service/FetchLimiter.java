package com.almothafar.yum.api.service;

import lombok.extern.slf4j.Slf4j;

import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Counts the api's calls to Spoonacular for one kind of text against its {@link FetchLimit}, for every caller at once. A call counts until its period has
 * passed, so the limit holds in any period, not only in fixed ones. A call it refuses isn't counted.
 */
@Slf4j
final class FetchLimiter {
    private final String kind;
    private final FetchLimit limit;
    private final InstantSource time;
    // When each call that still counts was made, the oldest first.
    private final Deque<Instant> calls = new ArrayDeque<>();
    // So that a stretch of refusals logs once, at its start.
    private boolean refusing;

    /**
     * @param kind  what the calls fetch, as the log names it: jokes, trivia
     * @param limit the most calls in any one period
     * @param time  the time the periods are counted in
     */
    FetchLimiter(String kind, FetchLimit limit, InstantSource time) {
        this.kind = kind;
        this.limit = limit;
        this.time = time;
    }

    /**
     * @return whether a call to Spoonacular may be made now; if so, it counts from now on
     */
    synchronized boolean tryAcquire() {
        final Instant now = time.instant();
        while (!calls.isEmpty() && !oldestCallStopsCounting().isAfter(now)) {
            calls.removeFirst();
        }

        if (calls.size() < limit.fetches()) {
            calls.addLast(now);
            refusing = false;
            return true;
        }

        if (!refusing) {
            log.info(
                    "Asked Spoonacular for {} {} times in {}, its limit; the next call can go at {}",
                    kind,
                    limit.fetches(),
                    limit.period(),
                    oldestCallStopsCounting()
            );
            refusing = true;
        }
        return false;
    }

    // When the oldest call that still counts stops counting, which frees a place for the next one.
    private Instant oldestCallStopsCounting() {
        return calls.peekFirst().plus(limit.period());
    }
}
