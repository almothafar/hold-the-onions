package com.almothafar.yum.api.service;

import com.almothafar.yum.api.client.UnchargedSpoonacularFailureException;

import lombok.extern.slf4j.Slf4j;

import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Counts the api's calls to Spoonacular for one kind of text against its {@link FetchLimit}, for every caller at once. A call counts until its period has
 * passed, so the limit holds in any period, not only in fixed ones. A call it refuses doesn't count, and neither does one Spoonacular charges nothing for.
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
     * Makes the call if the limit allows it now, and counts it from now on. A call Spoonacular answers with an error it charges nothing for gives its
     * place back; a call that gets no answer, such as a timeout, keeps it, since Spoonacular may have charged for it.
     *
     * @param call the call to Spoonacular, answering its text
     * @return the text, or nothing when the limit refuses the call or Spoonacular's answer has no text
     */
    Optional<String> fetch(Supplier<Optional<String>> call) {
        final Optional<Instant> madeAt = tryAcquire();
        if (madeAt.isEmpty()) {
            return Optional.empty();
        }

        // Outside the lock, so that a slow Spoonacular doesn't hold up the other callers.
        try {
            return call.get();
        } catch (UnchargedSpoonacularFailureException ex) {
            giveBack(madeAt.get());
            throw ex;
        }
    }

    // When the call that may go now counts from, or nothing when the limit refuses it.
    private synchronized Optional<Instant> tryAcquire() {
        final Instant now = time.instant();
        while (!calls.isEmpty() && !oldestCallStopsCounting().isAfter(now)) {
            calls.removeFirst();
        }

        if (calls.size() < limit.fetches()) {
            calls.addLast(now);
            refusing = false;
            return Optional.of(now);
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
        return Optional.empty();
    }

    // Other callers' calls may have gone while Spoonacular answered this one, so it takes back its own place, not the newest. Calls made at the same
    // time count the same, so any of them will do.
    private synchronized void giveBack(Instant madeAt) {
        calls.removeFirstOccurrence(madeAt);
    }

    // When the oldest call that still counts stops counting, which frees a place for the next one.
    private Instant oldestCallStopsCounting() {
        return calls.peekFirst().plus(limit.period());
    }
}
