package com.almothafar.yum.api.service;

import lombok.extern.slf4j.Slf4j;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Stops the api asking Spoonacular for jokes and trivia while fewer points of the day's quota are left than the reserve, so that searches keep them.
 * What is left comes from Spoonacular's latest charged answer, a search's included, so the stop ends when a later answer shows the reserve left, or at
 * midnight UTC, when the quota resets. Before the day's first charged answer it doesn't know what is left, and lets the call go: the fetch limit still
 * bounds what jokes and trivia spend.
 */
@Slf4j
final class QuotaReserve {
    private final BigDecimal reserve;
    private final Supplier<Optional<BigDecimal>> quotaLeftToday;
    // So that a stretch of stops logs once, at its start.
    private boolean stopping;

    /**
     * @param reserve        the points kept for searches
     * @param quotaLeftToday what Spoonacular's latest charged answer said is left of today's quota, or nothing before the day's first one
     */
    QuotaReserve(BigDecimal reserve, Supplier<Optional<BigDecimal>> quotaLeftToday) {
        this.reserve = reserve;
        this.quotaLeftToday = quotaLeftToday;
    }

    /**
     * @return whether the api may ask Spoonacular for a joke or trivia now
     */
    synchronized boolean allowsAFetch() {
        final Optional<BigDecimal> left = quotaLeftToday.get();
        final boolean allowed = left.isEmpty() || left.get().compareTo(reserve) >= 0;

        if (!allowed && !stopping) {
            log.info(
                    "Spoonacular has {} points of today's quota left, fewer than the reserve of {}; not asking for jokes or trivia until an answer "
                            + "shows more left or the quota resets at midnight UTC",
                    left.get(),
                    reserve
            );
        }
        stopping = !allowed;

        return allowed;
    }
}
